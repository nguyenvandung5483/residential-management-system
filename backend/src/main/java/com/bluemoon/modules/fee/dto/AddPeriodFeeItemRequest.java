package com.bluemoon.modules.fee.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record AddPeriodFeeItemRequest(
        @NotNull(message = "Vui lòng chọn loại phí") @Positive(message = "Mã loại phí chưa hợp lệ") Long feeTypeId,
        @NotNull(message = "Vui lòng nhập đơn giá") @DecimalMin(value = "0.01", message = "Đơn giá phải lớn hơn 0")
        @Digits(integer = 13, fraction = 2, message = "Đơn giá tối đa 13 chữ số nguyên và 2 chữ số thập phân") BigDecimal unitPrice,
        @Size(max = 120, message = "Tên khoản thu tối đa 120 ký tự") String customName) {
    public AddPeriodFeeItemRequest(Long feeTypeId, BigDecimal unitPrice) {
        this(feeTypeId, unitPrice, null);
    }
    @JsonAnySetter public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported period fee item field"); }
}
