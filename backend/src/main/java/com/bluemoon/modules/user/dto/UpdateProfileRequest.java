package com.bluemoon.modules.user.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank(message = "Vui lòng nhập họ và tên") @Size(max = 120, message = "Họ và tên tối đa 120 ký tự") String fullName,
        @Email(message = "Email chưa hợp lệ") @Size(max = 254, message = "Email tối đa 254 ký tự")
        @Pattern(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$", message = "Email chưa hợp lệ") String email,
        @Size(max = 20, message = "Số điện thoại quá dài")
        @Pattern(regexp = "\\+?[0-9]{7,15}", message = "Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +") String phone) {
    public UpdateProfileRequest {
        fullName = fullName == null ? null : fullName.strip();
        email = optional(email);
        phone = optional(phone);
    }

    private static String optional(String value) { return value == null || value.isBlank() ? null : value.strip(); }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported profile field"); }

    @Override public String toString() { return "UpdateProfileRequest[details=REDACTED]"; }
}
