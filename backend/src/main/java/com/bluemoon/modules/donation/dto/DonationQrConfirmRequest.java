package com.bluemoon.modules.donation.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record DonationQrConfirmRequest(
        Long householdId,
        @NotNull @Positive Long amount,
        @Size(max = 500) String note) {
}
