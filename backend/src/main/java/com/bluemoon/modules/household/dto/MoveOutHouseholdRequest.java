package com.bluemoon.modules.household.dto;

import com.bluemoon.common.QueryUtils;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record MoveOutHouseholdRequest(
        @NotNull(message = "Vui lòng nhập ngày chuyển đi")
        LocalDate moveOutDate,
        @NotBlank(message = "Vui lòng nhập lý do chuyển đi")
        @Size(max = 500, message = "Lý do tối đa 500 ký tự")
        String reason) {

    public MoveOutHouseholdRequest {
        reason = QueryUtils.optional(reason);
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Unsupported household move-out field: " + field);
    }

    @Override
    public String toString() { return "MoveOutHouseholdRequest[details=REDACTED]"; }
}
