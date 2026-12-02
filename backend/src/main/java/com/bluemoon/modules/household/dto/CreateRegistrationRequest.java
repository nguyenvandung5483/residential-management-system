package com.bluemoon.modules.household.dto;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.modules.household.entity.RegistrationType;
import com.bluemoon.modules.resident.entity.Gender;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CreateRegistrationRequest(
        @Positive(message = "Hộ gia đình chưa hợp lệ")
        Long householdId,
        @Positive(message = "Nhân khẩu chưa hợp lệ")
        Long residentId,
        @Valid
        TemporaryResidentInput newResident,
        @NotNull(message = "Vui lòng chọn loại đăng ký")
        RegistrationType registrationType,
        @NotNull(message = "Vui lòng nhập ngày bắt đầu")
        LocalDate startDate,
        LocalDate endDate,
        @Size(max = 255, message = "Địa chỉ / nơi đến tối đa 255 ký tự")
        String addressOrDestination,
        @NotBlank(message = "Vui lòng nhập lý do đăng ký")
        @Size(max = 500, message = "Lý do tối đa 500 ký tự")
        String reason) {

    public CreateRegistrationRequest {
        addressOrDestination = QueryUtils.optional(addressOrDestination);
        reason = QueryUtils.optional(reason);
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Unsupported registration field: " + field);
    }

    @Override
    public String toString() { return "CreateRegistrationRequest[details=REDACTED]"; }

    public record TemporaryResidentInput(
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
            @NotBlank(message = "Vui lòng nhập số định danh cá nhân")
            @Pattern(regexp = "[0-9]{12}", message = "Số định danh phải gồm đúng 12 chữ số")
            String identityNumber,
            @Size(max = 255, message = "Ghi chú tối đa 255 ký tự")
            String note) {

        public TemporaryResidentInput {
            fullName = QueryUtils.optional(fullName);
            relationship = QueryUtils.optional(relationship);
            phone = QueryUtils.optional(phone);
            identityNumber = identityNumber == null || identityNumber.isBlank() ? null : identityNumber.strip();
            note = QueryUtils.optional(note);
        }

        @JsonAnySetter
        public void rejectUnknown(String field, Object value) {
            throw new IllegalArgumentException("Unsupported temporary resident field: " + field);
        }

        @Override
        public String toString() { return "TemporaryResidentInput[details=REDACTED]"; }
    }
}
