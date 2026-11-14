package com.bluemoon.modules.user.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Vui lòng nhập mật khẩu hiện tại") @Size(max = 256, message = "Mật khẩu hiện tại quá dài") String currentPassword,
        @NotBlank(message = "Vui lòng nhập mật khẩu mới") @Size(min = 12, max = 72, message = "Mật khẩu mới cần 12–72 ký tự và tối đa 72 byte UTF-8") String newPassword,
        @NotBlank(message = "Vui lòng xác nhận mật khẩu mới") @Size(max = 72, message = "Mật khẩu xác nhận quá dài") String confirmPassword) {
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported password field"); }
    @Override public String toString() { return "ChangePasswordRequest[credentials=REDACTED]"; }
}
