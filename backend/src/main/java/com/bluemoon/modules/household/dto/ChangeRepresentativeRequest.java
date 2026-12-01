package com.bluemoon.modules.household.dto;

import com.bluemoon.common.QueryUtils;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ChangeRepresentativeRequest(
        @NotNull(message = "Vui lòng chọn thành viên làm chủ hộ mới")
        @Positive(message = "Thành viên chưa hợp lệ")
        Long residentId,
        @NotNull(message = "Vui lòng cấp tài khoản cho chủ hộ mới")
        @Valid
        CreateHouseholdRequest.AccountInput account,
        boolean previousHeadMoveOut,
        @Size(max = 60, message = "Quan hệ chủ hộ cũ tối đa 60 ký tự")
        String previousHeadRelationship,
        LocalDate effectiveDate,
        @NotBlank(message = "Vui lòng nhập lý do đổi chủ hộ")
        @Size(max = 500, message = "Lý do tối đa 500 ký tự")
        String reason) {

    public ChangeRepresentativeRequest {
        previousHeadRelationship = QueryUtils.optional(previousHeadRelationship);
        reason = QueryUtils.optional(reason);
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Unsupported representative change field: " + field);
    }

    @Override
    public String toString() { return "ChangeRepresentativeRequest[details=REDACTED]"; }
}
