package com.bluemoon.modules.user.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;

public record ChangeUserStatusRequest(@NotNull(message = "Vui lòng chọn trạng thái") Boolean active) {
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported status field"); }
}
