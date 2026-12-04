package com.bluemoon.modules.fee.dto;

import java.math.BigDecimal;
import java.time.Instant;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;

/** Counts describe the original completed batch, including on retries. */
public record StartFeePeriodResponse(String periodId, Instant collectionStartedAt, int invoiceCount,
                                     long skippedApartmentCount,
                                     @JsonSerialize(using=ToStringSerializer.class) BigDecimal totalAmount) {}
