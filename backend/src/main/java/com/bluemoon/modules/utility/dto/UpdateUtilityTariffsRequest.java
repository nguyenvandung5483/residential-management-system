package com.bluemoon.modules.utility.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

public record UpdateUtilityTariffsRequest(
        @NotNull(message = "Vui lòng nhập thuế VAT (%)")
        @DecimalMin(value = "0", message = "Thuế VAT phải từ 0% trở lên")
        BigDecimal vatRate,
        @NotNull(message = "Vui lòng nhập phí BVMT (%)")
        @DecimalMin(value = "0", message = "Phí BVMT phải từ 0% trở lên")
        BigDecimal envFeeRate,
        @NotEmpty(message = "Phải có ít nhất một bậc giá")
        @Valid
        List<TierInput> tiers
) {
    public record TierInput(
            @NotNull(message = "Thiếu giá trị từ mức")
            @DecimalMin(value = "0", message = "Mức bắt đầu phải >= 0")
            BigDecimal fromValue,
            BigDecimal toValue,
            @NotNull(message = "Vui lòng nhập đơn giá")
            @DecimalMin(value = "0.01", message = "Đơn giá phải lớn hơn 0")
            BigDecimal unitPrice
    ) {}
}
