package com.bluemoon.modules.apartment.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AssignOwnerRequest(@NotNull(message = "Vui lòng chọn chủ hộ") @Positive Long userId) {
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported owner field"); }
}
