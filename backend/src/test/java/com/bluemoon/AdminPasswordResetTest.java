package com.bluemoon;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.auth.controller.PasswordResetController;
import com.bluemoon.modules.auth.controller.PasswordResetController.AdminResetPasswordRequest;
import com.bluemoon.modules.billing.service.EmailNotificationService;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminPasswordResetTest {
    private final UserRepository users = mock(UserRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final PasswordResetController controller = new PasswordResetController(
            users, encoder, mock(EmailNotificationService.class));

    @Test
    void adminCanResetPasswordForEveryAccountRole() {
        var actor = new SessionUser(1L, "admin", "Admin", Role.ADMIN, 0);
        for (Role role : Role.values()) {
            var account = new UserAccount("target", encoder.encode("OldPassword"), "Target", role);
            when(users.findById(2L)).thenReturn(Optional.of(account));
            assertThat(controller.adminResetPassword(2L, new AdminResetPasswordRequest("NewPassword"), actor))
                    .containsEntry("ok", true);
            assertThat(encoder.matches("NewPassword", account.getPasswordHash())).isTrue();
            assertThat(encoder.matches("OldPassword", account.getPasswordHash())).isFalse();
            verify(users).save(account);
        }
    }

    @Test
    void nonAdminAndMissingIdentityCannotResetPasswords() {
        for (Role role : Role.values()) {
            if (role == Role.ADMIN) continue;
            assertForbidden(new SessionUser(3L, "other", "Other", role, 0));
        }
        assertForbidden(null);
        verifyNoInteractions(users);
    }

    private void assertForbidden(SessionUser actor) {
        assertThatThrownBy(() -> controller.adminResetPassword(2L, new AdminResetPasswordRequest("NewPassword"), actor))
                .isInstanceOfSatisfying(BusinessException.class, error -> {
                    assertThat(error.status()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(error.code()).isEqualTo("FORBIDDEN");
                });
    }
}
