package com.bluemoon.modules.resident.dto;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.modules.resident.entity.Gender;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.Locale;

public record CreateResidentRequest(
        @NotNull(message = "Vui lòng chọn hộ gia đình")
        @Positive(message = "Hộ gia đình chưa hợp lệ")
        Long householdId,
        @NotBlank(message = "Vui lòng nhập họ và tên")
        @Size(max = 120, message = "Họ và tên tối đa 120 ký tự")
        String fullName,
        @NotNull(message = "Vui lòng nhập ngày sinh")
        @PastOrPresent(message = "Ngày sinh không được ở tương lai")
        LocalDate birthDate,
        @NotNull(message = "Vui lòng chọn giới tính")
        Gender gender,
        @NotBlank(message = "Vui lòng nhập quan hệ với chủ hộ")
        @Size(max = 60, message = "Quan hệ tối đa 60 ký tự")
        String relationship,
        @Pattern(regexp = "\\+?[0-9]{7,15}", message = "Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +")
        String phone,
        @NotBlank
        @Pattern(regexp = "[0-9]{12}", message = "Số định danh phải gồm đúng 12 chữ số")
        String identityNumber,
        @Size(max = 255, message = "Ghi chú tối đa 255 ký tự")
        String note) {

    public CreateResidentRequest {
        fullName = QueryUtils.optional(fullName);
        relationship = QueryUtils.optional(relationship);
        phone = QueryUtils.optional(phone);
        identityNumber = identityNumber == null || identityNumber.isBlank()
                ? null
                : identityNumber.strip().toUpperCase(Locale.ROOT);
        note = QueryUtils.optional(note);
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Unsupported resident field: " + field);
    }

    @Override
    public String toString() { return "CreateResidentRequest[details=REDACTED]"; }
}
