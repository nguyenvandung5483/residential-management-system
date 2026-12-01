package com.bluemoon.modules.household.dto;

import com.bluemoon.common.QueryUtils;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record UpdateHouseholdRequest(
        @NotNull(message = "Vui lòng nhập ngày chuyển vào")
        LocalDate moveInDate,
        @Size(max = 255, message = "Ghi chú tối đa 255 ký tự")
        String note) {

    public UpdateHouseholdRequest {
        note = QueryUtils.optional(note);
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Unsupported household update field: " + field);
    }

    @Override
    public String toString() { return "UpdateHouseholdRequest[details=REDACTED]"; }
}
