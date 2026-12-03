package com.bluemoon.modules.fee.dto;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;
public record UpdateFeePeriodRequest(
    @NotBlank(message="Vui lòng nhập tên đợt thu") @Size(max=150,message="Tên đợt thu tối đa 150 ký tự") String name,
    @Size(max=500,message="Mô tả tối đa 500 ký tự") String description) {
    @JsonAnySetter public void rejectUnknown(String field,Object value) { throw new IllegalArgumentException("Unsupported period field"); }
}
