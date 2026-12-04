package com.bluemoon.modules.receipt.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
public record CreateQrPaymentRequest(@NotBlank @Pattern(regexp="[A-Za-z0-9_.:/-]{1,100}") String requestId) {}
