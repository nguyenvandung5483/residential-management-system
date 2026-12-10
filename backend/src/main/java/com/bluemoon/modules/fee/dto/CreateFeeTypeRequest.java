package com.bluemoon.modules.fee.dto;

import com.bluemoon.common.QueryUtils;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;
import java.util.Locale;

public record CreateFeeTypeRequest(
        @NotBlank(message = "Vui lòng chọn mã khoản phí")
        @Pattern(regexp = "SERVICE|MANAGEMENT|PARKING_MOTORBIKE|PARKING_CAR|INTERNET|MAINTENANCE|EXTRA_FEE", message = "Mã khoản phí không được hỗ trợ") String code,
        @NotBlank(message = "Vui lòng nhập tên khoản phí")
        @Size(max = 120, message = "Tên khoản phí tối đa 120 ký tự") String name,
        @Size(max = 500, message = "Mô tả tối đa 500 ký tự") String description) {
    public CreateFeeTypeRequest {
        code = code == null ? null : code.strip().toUpperCase(Locale.ROOT);
        name = name == null ? null : name.strip();
        description = QueryUtils.optional(description);
    }
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported fee type field"); }
}
