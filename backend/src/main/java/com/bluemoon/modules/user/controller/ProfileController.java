package com.bluemoon.modules.user.controller;

import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.modules.user.service.ProfileService;
import com.bluemoon.modules.user.dto.UpdateProfileRequest;
import jakarta.validation.Valid;
import com.bluemoon.security.SessionUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("/api/users/me")
public class ProfileController {
    private final ProfileService profiles;
    public ProfileController(ProfileService profiles) { this.profiles = profiles; }

    @GetMapping
    public ResponseEntity<?> me(@AuthenticationPrincipal SessionUser user) {
        return profiles.readOwnProfile(user.id())
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(401).body(ApiErrorResponse.of("UNAUTHENTICATED", "Vui lòng đăng nhập")));
    }

    @PutMapping
    public ResponseEntity<?> update(@AuthenticationPrincipal SessionUser user, @Valid @RequestBody UpdateProfileRequest body) {
        return profiles.updateOwnProfile(user, body)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(401).body(ApiErrorResponse.of("UNAUTHENTICATED", "Vui lòng đăng nhập")));
    }
}
