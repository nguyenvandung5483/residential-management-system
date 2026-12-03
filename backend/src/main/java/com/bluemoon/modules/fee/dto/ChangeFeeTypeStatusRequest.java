package com.bluemoon.modules.fee.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;

public record ChangeFeeTypeStatusRequest(@NotNull(message = "Vui lòng chọn trạng thái sử dụng") Boolean active) {
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported fee type field"); }
}
