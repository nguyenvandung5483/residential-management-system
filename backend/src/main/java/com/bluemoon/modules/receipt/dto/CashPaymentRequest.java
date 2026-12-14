package com.bluemoon.modules.receipt.dto;

import jakarta.validation.constraints.*;

public record CashPaymentRequest(
        @NotBlank @Pattern(regexp="[A-Za-z0-9_.:/-]{1,100}") String requestId,
        @NotNull @AssertTrue Boolean confirmed) {}
