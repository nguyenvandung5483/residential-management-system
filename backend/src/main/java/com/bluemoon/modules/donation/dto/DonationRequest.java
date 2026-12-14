package com.bluemoon.modules.donation.dto;

import com.bluemoon.modules.receipt.entity.PaymentMethod;
import jakarta.validation.constraints.*;

public record DonationRequest(
        @NotNull Long householdId,
        @NotNull @Positive Long amount,
        @Size(max = 500) String note,
        PaymentMethod paymentMethod) {
    public DonationRequest(Long householdId, Long amount, String note) {
        this(householdId, amount, note, PaymentMethod.CASH);
    }
}
