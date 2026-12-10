package com.bluemoon.modules.utility.dto;

import com.bluemoon.modules.utility.entity.UtilityType;
import java.math.BigDecimal;
import java.time.Instant;

public record UtilityReadingRowResponse(
        String id,
        String apartmentId,
        String apartmentCode,
        String householdId,
        String headName,
        UtilityType utilityType,
        BigDecimal previousReading,
        BigDecimal currentReading,
        BigDecimal consumption,
        boolean meterReset,
        String note,
        Instant recordedAt,
        String invoiceId,
        String invoiceStatus,
        BigDecimal totalAmount,
        UtilityTierBreakdown breakdown
) {}
