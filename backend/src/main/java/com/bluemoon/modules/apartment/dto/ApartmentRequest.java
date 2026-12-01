package com.bluemoon.modules.apartment.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.Locale;

public record ApartmentRequest(
        @NotBlank(message = "Vui lòng nhập mã căn hộ")
        @Size(max = 32, message = "Mã căn hộ tối đa 32 ký tự")
        String code,
        @NotNull(message = "Vui lòng nhập tầng") @Min(value = 1, message = "Tầng từ 1 đến 30") @Max(value = 30, message = "Tầng từ 1 đến 30") Integer floor,
        @NotNull(message = "Vui lòng nhập diện tích") @DecimalMin(value = "0.01", message = "Diện tích phải lớn hơn 0")
        @DecimalMax(value = "99999999.99", message = "Diện tích tối đa 99.999.999,99 m²")
        @Digits(integer = 8, fraction = 2, message = "Diện tích có tối đa 2 chữ số thập phân") BigDecimal area) {
    public ApartmentRequest {
        code = code == null ? null : code.strip().toUpperCase(Locale.ROOT);
    }
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported apartment field"); }
    @Override public String toString() { return "ApartmentRequest[code=" + code + "]"; }
}
