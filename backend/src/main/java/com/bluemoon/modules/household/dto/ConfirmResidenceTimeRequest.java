package com.bluemoon.modules.household.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record ConfirmResidenceTimeRequest(@NotNull Instant effectiveAt,
        @NotBlank @Size(max=500) String reason) {}
