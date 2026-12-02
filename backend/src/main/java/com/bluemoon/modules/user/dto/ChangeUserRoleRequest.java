package com.bluemoon.modules.user.dto;

import com.bluemoon.modules.user.entity.Role;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;

public record ChangeUserRoleRequest(@NotNull(message = "Vui lòng chọn vai trò") @ManagementRoleOnly Role role) {
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported role field"); }
}
