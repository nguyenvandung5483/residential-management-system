package com.bluemoon.modules.household.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ChangeRepresentativeRequest(
        @NotNull(message = "Vui lòng chọn người đại diện")
        @Positive(message = "Thành viên chưa hợp lệ")
        Long residentId,
        @jakarta.validation.Valid CreateHouseholdRequest.AccountInput account) {

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Unsupported representative change field: " + field);
    }
}
