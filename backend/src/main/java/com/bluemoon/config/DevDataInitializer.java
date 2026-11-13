package com.bluemoon.config;

import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("dev")
@ConditionalOnProperty(name = "app.bootstrap.enabled", havingValue = "true")
public class DevDataInitializer implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String adminUsername;
    private final String adminPassword;
    private final String staffUsername;
    private final String staffPassword;

    public DevDataInitializer(UserRepository users, PasswordEncoder encoder,
            @Value("${app.bootstrap.admin-username}") String adminUsername,
            @Value("${app.bootstrap.admin-password}") String adminPassword,
            @Value("${app.bootstrap.staff-username}") String staffUsername,
            @Value("${app.bootstrap.staff-password}") String staffPassword) {
        this.users = users;
        this.encoder = encoder;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
        this.staffUsername = staffUsername;
        this.staffPassword = staffPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminUsername.equalsIgnoreCase(staffUsername)) {
            throw new IllegalStateException("Dev ADMIN and STAFF must have different usernames");
        }
        createIfMissing(adminUsername, adminPassword, "Quản trị BlueMoon", Role.ADMIN);
        createIfMissing(staffUsername, staffPassword, "Nhân viên BlueMoon", Role.STAFF);
    }

    private void createIfMissing(String username, String password, String name, Role role) {
        if (username.isBlank() || username.length() > 64) {
            throw new IllegalStateException("Dev username must contain 1 to 64 characters");
        }
        if (users.findByUsername(username).isPresent()) return;
        if (password.length() < 12 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Dev passwords must contain at least 12 characters and at most 72 UTF-8 bytes");
        }
        users.save(new UserAccount(username, encoder.encode(password), name, role));
    }
}
