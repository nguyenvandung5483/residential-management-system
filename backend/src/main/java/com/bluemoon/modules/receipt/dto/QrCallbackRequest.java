package com.bluemoon.modules.receipt.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record QrCallbackRequest(@NotBlank @Size(max=100) String eventId,@NotBlank @Size(max=100) String providerReference,
 @NotBlank @Size(max=100) String sourceTransactionId,@NotNull @DecimalMin("0") BigDecimal amount,
 @NotBlank @Pattern(regexp="[A-Z]{3}") String currency,@NotBlank @Pattern(regexp="SUCCESS|PENDING|FAILED|EXPIRED") String status) {}
