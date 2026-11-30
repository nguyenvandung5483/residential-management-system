package com.bluemoon.modules.resident.dto;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.resident.entity.ResidentStatus;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.Locale;

public record CreateResidentRequest(
        @NotNull(message = "Vui lòng chọn hộ gia đình")
        @Positive(message = "Hộ gia đình chưa hợp lệ")
        Long householdId,
        @NotBlank(message = "Vui lòng nhập họ và tên")
        @Size(max = 120, message = "Họ và tên tối đa 120 ký tự")
        String fullName,
        LocalDate dateOfBirth,
        Gender gender,
        @NotBlank(message = "Vui lòng nhập quan hệ với người đại diện")
        @Size(max = 60, message = "Quan hệ tối đa 60 ký tự")
        String relationship,
        @Pattern(regexp = "\\+?[0-9]{7,15}", message = "Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +")
        String phone,
        @Pattern(regexp = "[A-Za-z0-9]{8,20}", message = "Số CCCD/định danh gồm 8–20 ký tự chữ hoặc số")
        String nationalId,
        @Email(message = "Email chưa hợp lệ")
        @Size(max = 254, message = "Email tối đa 254 ký tự")
        String email,
        ResidentStatus status,
        @Size(max = 255, message = "Ghi chú tối đa 255 ký tự")
        String note) {

    public CreateResidentRequest {
        fullName = QueryUtils.optional(fullName);
        relationship = QueryUtils.optional(relationship);
        phone = QueryUtils.optional(phone);
        nationalId = nationalId == null || nationalId.isBlank() ? null : nationalId.strip().toUpperCase(Locale.ROOT);
        email = QueryUtils.optional(email);
        note = QueryUtils.optional(note);
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Unsupported resident field: " + field);
    }

    @Override
    public String toString() { return "CreateResidentRequest[details=REDACTED]"; }
}
