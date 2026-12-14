package com.bluemoon.security;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.util.Map;

@Component
public class AdminWriteGuard {
    private final UserRepository users;

    public AdminWriteGuard(UserRepository users) {
        this.users = users;
    }

    public void authorizeAdmin(SessionUser actor, String forbiddenMessage) {
        authorize(actor, forbiddenMessage, false, true);
    }

    public void authorizeManagement(SessionUser actor, String forbiddenMessage) {
        authorize(actor, forbiddenMessage, true, true);
    }

    public void authorizeManagementRead(SessionUser actor, String forbiddenMessage) {
        authorize(actor, forbiddenMessage, true, false);
    }

    private void authorize(SessionUser actor, String forbiddenMessage, boolean allowStaff, boolean writeLock) {
        if (actor == null) {
            throw expired();
        }
        var current = (writeLock ? users.findLockedById(actor.id()) : users.findById(actor.id()))
                .orElseThrow(AdminWriteGuard::expired);
        if (!current.isActive() || current.getAuthVersion() != actor.authVersion()) {
            throw expired();
        }
        if (current.getRole() != Role.ADMIN && !(allowStaff && current.getRole() == Role.STAFF)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", forbiddenMessage, Map.of());
        }
    }

    private static BusinessException expired() {
        return new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                "Thông tin đăng nhập đã thay đổi. Vui lòng đăng nhập lại", Map.of());
    }
}
