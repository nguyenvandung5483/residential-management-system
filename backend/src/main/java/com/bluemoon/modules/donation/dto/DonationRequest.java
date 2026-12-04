package com.bluemoon.modules.donation.dto;
import jakarta.validation.constraints.*;
public record DonationRequest(@NotNull Long householdId,@NotNull @Positive Long amount,@Size(max=500) String note) {}
