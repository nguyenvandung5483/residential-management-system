package com.bluemoon.modules.utility.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record ConfirmUtilityReadingsRequest(
        @NotEmpty(message = "Danh sách chỉ số không được để trống")
        @Valid
        List<RowInput> rows
) {
    public record RowInput(
            @NotBlank(message = "Thiếu mã căn hộ")
            @Size(max = 32, message = "Mã căn hộ tối đa 32 ký tự")
            String apartmentCode,
            @NotNull(message = "Thiếu chỉ số điện cũ")
            @DecimalMin(value = "0", message = "Chỉ số điện cũ phải >= 0")
            BigDecimal electricityPrevious,
            @NotNull(message = "Thiếu chỉ số điện mới")
            @DecimalMin(value = "0", message = "Chỉ số điện mới phải >= 0")
            BigDecimal electricityCurrent,
            boolean electricityMeterReset,
            @NotNull(message = "Thiếu chỉ số nước cũ")
            @DecimalMin(value = "0", message = "Chỉ số nước cũ phải >= 0")
            BigDecimal waterPrevious,
            @NotNull(message = "Thiếu chỉ số nước mới")
            @DecimalMin(value = "0", message = "Chỉ số nước mới phải >= 0")
            BigDecimal waterCurrent,
            boolean waterMeterReset,
            @Size(max = 255, message = "Ghi chú tối đa 255 ký tự")
            String note
    ) {}
}
