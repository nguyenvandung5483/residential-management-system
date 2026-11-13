package com.bluemoon.modules.auth.service;

import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
        this.dummyHash = encoder.encode("Unknown-Account-Timing-Only");
    }

    @Transactional(readOnly = true)
    public SessionUser authenticate(String username, String password) {
        var account = users.findByUsername(username.trim()).orElse(null);
        boolean matches = password.getBytes(StandardCharsets.UTF_8).length <= 72
                && encoder.matches(password, account == null ? dummyHash : account.getPasswordHash());
        if (!matches || account == null || !account.isActive()) throw new BadCredentialsException("Invalid credentials");
        return SessionUser.from(account);
    }
}
