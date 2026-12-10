package com.bluemoon.modules.utility.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;

public record UtilityTierBreakdown(
        BigDecimal previousReading,
        BigDecimal currentReading,
        BigDecimal consumption,
        @JsonProperty("isMeterReset") boolean isMeterReset,
        List<TierLine> tiers,
        BigDecimal subtotal,
        BigDecimal vatRate,
        BigDecimal vatAmount,
        BigDecimal envFeeRate,
        BigDecimal envFeeAmount,
        BigDecimal totalAmount
) {
    public UtilityTierBreakdown {
        tiers = tiers == null ? List.of() : List.copyOf(tiers);
    }

    public record TierLine(
            int tierOrder,
            BigDecimal from,
            BigDecimal to,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal amount
    ) {}
}
