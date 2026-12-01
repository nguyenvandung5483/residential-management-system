package com.bluemoon.modules.household.dto;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.resident.entity.ResidentStatus;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.Locale;

public record CreateHouseholdRequest(
        @Size(max = 32, message = "Mã hộ tối đa 32 ký tự")
        @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]{0,31}", message = "Mã hộ gồm 1–32 chữ/số hoặc dấu . _ -; bắt đầu bằng chữ/số")
        String code,
        @NotNull(message = "Vui lòng chọn căn hộ")
        @Positive(message = "Căn hộ chưa hợp lệ")
        Long apartmentId,
        @NotNull(message = "Vui lòng nhập ngày chuyển vào")
        LocalDate moveInDate,
        @Size(max = 255, message = "Ghi chú tối đa 255 ký tự")
        String note,
        @Valid
        @NotNull(message = "Vui lòng nhập thông tin người đại diện")
        RepresentativeInput representative,
        @Valid @NotNull(message = "Vui lòng nhập tài khoản chủ hộ") AccountInput account) {

    public CreateHouseholdRequest {
        code = code == null || code.isBlank() ? null : code.strip().toUpperCase(Locale.ROOT);
        note = QueryUtils.optional(note);
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Unsupported household field: " + field);
    }

    @Override
    public String toString() { return "CreateHouseholdRequest[details=REDACTED]"; }

    public record AccountInput(
            @NotBlank @Size(max=64) @Pattern(regexp="[A-Za-z0-9._-]{3,64}") String username,
            @NotBlank @Size(min=6, max=72) String password,
            @Email @Size(max=254) @Pattern(regexp="^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$") String email) {
        public AccountInput {
            username = QueryUtils.optional(username);
            email = QueryUtils.optional(email);
        }
        @JsonAnySetter public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported account field"); }
        @Override public String toString() { return "AccountInput[REDACTED]"; }
    }

    public record RepresentativeInput(
            @NotBlank(message = "Vui lòng nhập họ tên người đại diện")
            @Size(max = 120, message = "Họ và tên tối đa 120 ký tự")
            String fullName,
            LocalDate dateOfBirth,
            Gender gender,
            @Pattern(regexp = "\\+?[0-9]{7,15}", message = "Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +")
            String phone,
            @Pattern(regexp = "[A-Za-z0-9]{8,20}", message = "Số CCCD/định danh gồm 8–20 ký tự chữ hoặc số")
            String nationalId,
            ResidentStatus status,
            @Size(max = 255, message = "Ghi chú tối đa 255 ký tự")
            String note) {

        public RepresentativeInput {
            fullName = QueryUtils.optional(fullName);
            phone = QueryUtils.optional(phone);
            nationalId = nationalId == null || nationalId.isBlank() ? null : nationalId.strip().toUpperCase(Locale.ROOT);
            note = QueryUtils.optional(note);
        }

        @JsonAnySetter
        public void rejectUnknown(String field, Object value) {
            throw new IllegalArgumentException("Unsupported representative field: " + field);
        }

        @Override
        public String toString() { return "RepresentativeInput[details=REDACTED]"; }
    }
}
