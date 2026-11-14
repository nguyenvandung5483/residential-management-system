package com.bluemoon.modules.user.service;

import com.bluemoon.modules.user.dto.ProfileResponse;
import com.bluemoon.modules.user.dto.UpdateProfileRequest;
import com.bluemoon.security.SessionUser;
import java.time.Instant;
import com.bluemoon.modules.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;

@Service
public class ProfileService {
    private final UserRepository users;
    public ProfileService(UserRepository users) { this.users = users; }

    @Transactional(readOnly = true)
    public Optional<ProfileResponse> readOwnProfile(Long authenticatedUserId) {
        return users.findById(authenticatedUserId).map(ProfileResponse::from);
    }

    @Transactional
    public Optional<ProfileResponse> updateOwnProfile(SessionUser user, UpdateProfileRequest body) {
        int updated = users.updateOwnProfile(user.id(), user.authVersion(), body.fullName(), body.email(), body.phone(), Instant.now());
        return updated == 1 ? users.findById(user.id()).map(ProfileResponse::from) : Optional.empty();
    }
}
