package com.bluemoon.modules.user.service;

import com.bluemoon.modules.user.dto.ChangePasswordRequest;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;

@Service
public class PasswordService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    public PasswordService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional
    public void change(SessionUser identity, ChangePasswordRequest body) {
        if (body.currentPassword().getBytes(StandardCharsets.UTF_8).length > 72) invalid("currentPassword", "Mật khẩu hiện tại tối đa 72 byte UTF-8");
        if (body.newPassword().getBytes(StandardCharsets.UTF_8).length > 72) invalid("newPassword", "Mật khẩu mới tối đa 72 byte UTF-8");
        if (!body.newPassword().equals(body.confirmPassword())) invalid("confirmPassword", "Mật khẩu xác nhận chưa khớp");
        var account = users.findById(identity.id()).orElseThrow(PasswordService::expired);
        if (!account.isActive() || account.getAuthVersion() != identity.authVersion()) throw expired();
        if (!encoder.matches(body.currentPassword(), account.getPasswordHash())) {
            throw new PasswordChangeException(HttpStatus.BAD_REQUEST, "CURRENT_PASSWORD_INVALID", "Mật khẩu hiện tại không đúng",
                    Map.of("currentPassword", "Mật khẩu hiện tại không đúng"));
        }
        if (body.newPassword().equals(body.currentPassword())) invalid("newPassword", "Mật khẩu mới phải khác mật khẩu hiện tại");
        // Compare the version and original hash at write time: only one concurrent change can win.
        int changed = users.changeOwnPassword(identity.id(), identity.authVersion(), account.getPasswordHash(), encoder.encode(body.newPassword()), Instant.now());
        if (changed != 1) throw expired();
    }

    private static void invalid(String field, String message) {
        throw new PasswordChangeException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Dữ liệu chưa hợp lệ", Map.of(field, message));
    }
    private static PasswordChangeException expired() {
        return new PasswordChangeException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Thông tin đăng nhập đã thay đổi. Vui lòng đăng nhập lại", Map.of());
    }
}
