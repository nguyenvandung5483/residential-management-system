package com.bluemoon.modules.auth.controller;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.billing.service.EmailNotificationService;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api")
public class PasswordResetController {
    private record ResetEntry(Long userId, Instant expiresAt) {}

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailNotificationService emailNotificationService;
    private final Map<String, ResetEntry> resetTokens = new ConcurrentHashMap<>();

    @Value("${bluemoon.app.frontend-url:http://127.0.0.1:5173}")
    private String frontendUrl;

    public PasswordResetController(UserRepository userRepository,
                                   PasswordEncoder passwordEncoder,
                                   EmailNotificationService emailNotificationService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailNotificationService = emailNotificationService;
    }

    public record ForgotPasswordRequest(String email) {}
    public record ResetPasswordRequest(String token, String newPassword) {}

    @PostMapping("/auth/forgot-password")
    public Map<String, Boolean> forgotPassword(@RequestBody ForgotPasswordRequest request) {
        if (request == null || request.email() == null || request.email().isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "EMAIL_REQUIRED", "Vui lòng nhập địa chỉ email", Map.of());
        }
        String targetEmail = request.email().trim().toLowerCase();
        userRepository.findAll().stream()
                .filter(u -> u.getEmail() != null && u.getEmail().trim().toLowerCase().equals(targetEmail) && u.isActive())
                .findFirst()
                .ifPresent(user -> {
                    String token = UUID.randomUUID().toString();
                    resetTokens.put(token, new ResetEntry(user.getId(), Instant.now().plusSeconds(900)));
                    String link = frontendUrl + "/reset-password?token=" + token;
                    emailNotificationService.sendPasswordResetEmail(user.getEmail(), user.getFullName(), link);
                });
        return Map.of("ok", true);
    }

    @PostMapping("/auth/reset-password")
    public Map<String, Boolean> resetPassword(@RequestBody ResetPasswordRequest request) {
        if (request == null || request.token() == null || request.newPassword() == null || request.newPassword().length() < 6) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_RESET_REQUEST", "Token không hợp lệ hoặc mật khẩu mới phải có ít nhất 6 ký tự", Map.of());
        }
        ResetEntry entry = resetTokens.remove(request.token().trim());
        if (entry == null || entry.expiresAt().isBefore(Instant.now())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "TOKEN_EXPIRED", "Liên kết đặt lại mật khẩu đã hết hạn hoặc không hợp lệ", Map.of());
        }
        UserAccount user = userRepository.findById(entry.userId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy tài khoản", Map.of()));
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        return Map.of("ok", true);
    }

    public record AdminResetPasswordRequest(String newPassword) {}

    @PostMapping("/users/{id}/admin-reset-password")
    public Map<String, Boolean> adminResetPassword(@PathVariable Long id,
                                                   @RequestBody AdminResetPasswordRequest request,
                                                   @AuthenticationPrincipal SessionUser actor) {
        if (actor == null || actor.role() != Role.ADMIN) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Chỉ Quản trị viên mới có quyền đặt lại mật khẩu trực tiếp", Map.of());
        }
        if (request == null || request.newPassword() == null || request.newPassword().length() < 6) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_PASSWORD", "Mật khẩu mới phải có ít nhất 6 ký tự", Map.of());
        }
        UserAccount user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy tài khoản", Map.of()));
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        return Map.of("ok", true);
    }
}
