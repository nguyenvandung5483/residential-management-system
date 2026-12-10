package com.bluemoon.modules.fee.dto;

import com.bluemoon.modules.fee.entity.FeePeriodType;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;

public record CreateFeePeriodRequest(
        @NotNull(message = "Vui lòng nhập năm") @Min(value = 1, message = "Năm từ 1 đến 9999") @Max(value = 9999, message = "Năm từ 1 đến 9999") Integer year,
        @NotNull(message = "Vui lòng nhập tháng") @Min(value = 1, message = "Tháng từ 1 đến 12") @Max(value = 12, message = "Tháng từ 1 đến 12") Integer month,
        @NotBlank(message="Vui lòng nhập tên đợt thu") @Size(max=150,message="Tên đợt thu tối đa 150 ký tự") String name,
        @Size(max=500,message="Mô tả tối đa 500 ký tự") String description,
        @NotNull(message="Vui lòng nhập hạn thanh toán") java.time.LocalDate dueDate,
        @NotNull(message="Vui lòng nhập ngày kết thúc dự kiến") java.time.LocalDate expectedEndDate,
        FeePeriodType periodType) {
    public CreateFeePeriodRequest(Integer year, Integer month, String name, String description, java.time.LocalDate dueDate, java.time.LocalDate expectedEndDate) {
        this(year, month, name, description, dueDate, expectedEndDate, FeePeriodType.MONTHLY_GENERAL);
    }
    @JsonAnySetter public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported fee period field"); }
}
