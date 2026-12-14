package com.bluemoon.modules.household.dto;

import com.bluemoon.common.QueryUtils;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record EndRegistrationRequest(
        @NotNull(message = "Vui lòng nhập ngày hiệu lực kết thúc")
        LocalDate effectiveDate,
        @jakarta.validation.constraints.NotBlank(message = "Vui lòng nhập lý do kết thúc đăng ký")
        @Size(max = 500, message = "Lý do tối đa 500 ký tự")
        String reason) {

    public EndRegistrationRequest {
        reason = QueryUtils.optional(reason);
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Unsupported registration end field: " + field);
    }

    @Override
    public String toString() { return "EndRegistrationRequest[details=REDACTED]"; }
}
