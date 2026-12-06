package com.bluemoon.modules.fee.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record StartFeePeriodRequest(@Size(max=1000) List<@Valid PayerChoice> payerChoices) {
    public record PayerChoice(@NotNull @Positive Long apartmentId,@NotBlank @Size(max=80) String optionKey) {}
    @JsonAnySetter public void rejectUnknown(String field,Object value) { throw new IllegalArgumentException("Unsupported start field"); }
}
