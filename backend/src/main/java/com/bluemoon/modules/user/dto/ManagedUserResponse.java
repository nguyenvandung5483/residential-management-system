package com.bluemoon.modules.user.dto;

import com.bluemoon.modules.user.entity.UserAccount;
import java.time.Instant;

public record ManagedUserResponse(String id, String username, String fullName, String email, String phone,
        String role, boolean active, Instant createdAt, Instant updatedAt, boolean residing) {
    public static ManagedUserResponse from(UserAccount user) {
        return new ManagedUserResponse(user.getId().toString(), user.getUsername(), user.getFullName(),
                user.getEmail(), user.getPhone(), user.getRole().name(), user.isActive(), user.getCreatedAt(), user.getUpdatedAt(), false);
    }
}
