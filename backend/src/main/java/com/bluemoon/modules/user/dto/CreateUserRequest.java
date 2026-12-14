package com.bluemoon.modules.user.dto;

import com.bluemoon.modules.user.entity.Role;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank(message = "Vui lòng nhập tên đăng nhập")
        @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]{2,63}", message = "Tên đăng nhập gồm 3–64 chữ/số hoặc dấu . _ -; bắt đầu bằng chữ/số") String username,
        @NotBlank(message = "Vui lòng nhập mật khẩu khởi tạo")
        @Size(min = 6, max = 72, message = "Mật khẩu cần ít nhất 6 ký tự và tối đa 72 byte UTF-8") String password,
        @NotBlank(message = "Vui lòng nhập họ và tên") @Size(max = 120, message = "Họ và tên tối đa 120 ký tự") String fullName,
        @ManagementRoleOnly Role role) {
    public CreateUserRequest {
        username = username == null ? null : username.strip();
        fullName = fullName == null ? null : fullName.strip();
        role = role == null ? Role.STAFF : role;
    }
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported account field"); }
    @Override public String toString() { return "CreateUserRequest[details=REDACTED]"; }
}
