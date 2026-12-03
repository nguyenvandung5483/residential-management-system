package com.bluemoon.modules.fee.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record UpdatePeriodTimingRequest(
    @NotBlank @Pattern(regexp="0|[1-9][0-9]{0,18}") String expectedRevision,
    @NotNull(message="Vui lòng nhập ngày kết thúc dự kiến") LocalDate expectedEndDate,
    @Size(max=500,message="Lý do tối đa 500 ký tự") String reason, java.time.LocalDate dueDate) {
    public UpdatePeriodTimingRequest(String revision,java.time.LocalDate end,String reason) { this(revision,end,reason,null); }
    @JsonAnySetter public void rejectUnknown(String field,Object value) { throw new IllegalArgumentException("Unsupported timing field"); }
}
