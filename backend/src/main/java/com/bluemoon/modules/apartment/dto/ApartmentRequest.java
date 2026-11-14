package com.bluemoon.modules.apartment.dto;

import com.bluemoon.modules.apartment.entity.ApartmentStatus;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.Locale;

public record ApartmentRequest(
        String code,
        @NotNull(message = "Vui lòng nhập tầng") @Min(value = 1, message = "Tầng từ 1 đến 100") @Max(value = 100, message = "Tầng từ 1 đến 100") Integer floor,
        @NotNull(message = "Vui lòng nhập diện tích") @DecimalMin(value = "0.01", message = "Diện tích phải lớn hơn 0")
        @DecimalMax(value = "100000", message = "Diện tích tối đa 100.000 m²")
        @Digits(integer = 6, fraction = 2, message = "Diện tích có tối đa 2 chữ số thập phân") BigDecimal area,
        @NotNull(message = "Vui lòng chọn trạng thái") ApartmentStatus status,
        @Size(max = 120, message = "Họ tên người chịu phí tối đa 120 ký tự") String payerName,
        @Pattern(regexp = "\\+?[0-9]{7,15}", message = "Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +") String payerPhone,
        @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự") String payerAddress, @Positive Long ownerUserId) {
    public ApartmentRequest(String code, Integer floor, BigDecimal area, ApartmentStatus status, String payerName, String payerPhone, String payerAddress) {
        this(code, floor, area, status, payerName, payerPhone, payerAddress, null);
    }
    public ApartmentRequest {
        code = code == null ? null : code.strip().toUpperCase(Locale.ROOT);
        payerName = optional(payerName);
        payerPhone = optional(payerPhone);
        payerAddress = optional(payerAddress);
    }
    private static String optional(String value) { return value == null || value.isBlank() ? null : value.strip(); }
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported apartment field"); }
    @Override public String toString() { return "ApartmentRequest[details=REDACTED]"; }
}
