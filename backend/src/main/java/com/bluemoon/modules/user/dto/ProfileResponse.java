package com.bluemoon.modules.user.dto;

import com.bluemoon.modules.user.entity.UserAccount;
import java.time.Instant;

public record ProfileResponse(String id, String username, String fullName, String email, String phone,
                              String role, Instant createdAt, Instant updatedAt) {
    public static ProfileResponse from(UserAccount account) {
        return new ProfileResponse(account.getId().toString(), account.getUsername(), account.getFullName(),
                account.getEmail(), account.getPhone(), account.getRole().name(), account.getCreatedAt(), account.getUpdatedAt());
    }
}
