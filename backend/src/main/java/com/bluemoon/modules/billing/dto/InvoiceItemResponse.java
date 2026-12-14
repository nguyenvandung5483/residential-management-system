package com.bluemoon.modules.billing.dto;

import java.math.BigDecimal;

public record InvoiceItemResponse(
        Long id,
        Long feeTypeId,
        String feeName,
        String calculationMethod,
        BigDecimal unitPrice,
        BigDecimal quantity,
        BigDecimal amount,
        java.util.List<com.bluemoon.modules.invoice.dto.VehicleChargeSnapshot> vehiclesSnapshot,
        com.bluemoon.modules.utility.dto.UtilityTierBreakdown tierBreakdown
) {}
