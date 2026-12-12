package com.bluemoon.modules.fee.dto;

import com.bluemoon.common.QueryUtils;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;

public record UpdateFeeTypeRequest(
        @NotBlank(message = "Vui lòng nhập tên khoản phí")
        @Size(max = 120, message = "Tên khoản phí tối đa 120 ký tự") String name,
        @Size(max = 500, message = "Mô tả tối đa 500 ký tự") String description,
        @DecimalMin(value="0.01", message="Đơn giá mặc định phải lớn hơn 0")
        @Digits(integer=13, fraction=2, message="Đơn giá tối đa 13 chữ số nguyên và 2 số lẻ") java.math.BigDecimal defaultUnitPrice) {
    public UpdateFeeTypeRequest(String name, String description) { this(name, description, null); }
    public UpdateFeeTypeRequest {
        name = name == null ? null : name.strip();
        description = QueryUtils.optional(description);
    }
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported fee type field"); }
}
