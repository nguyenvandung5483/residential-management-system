package com.bluemoon.modules.resident.dto;

import com.bluemoon.common.QueryUtils;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record MoveOutResidentRequest(
        @NotNull(message = "Vui lòng nhập ngày hiệu lực")
        LocalDate effectiveDate,
        @NotBlank(message = "Vui lòng nhập lý do chuyển đi")
        @Size(max = 500, message = "Lý do tối đa 500 ký tự")
        String reason) {

    public MoveOutResidentRequest {
        reason = QueryUtils.optional(reason);
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Unsupported resident move-out field: " + field);
    }

    @Override
    public String toString() { return "MoveOutResidentRequest[details=REDACTED]"; }
}
