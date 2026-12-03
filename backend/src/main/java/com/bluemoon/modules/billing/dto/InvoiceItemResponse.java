package com.bluemoon.modules.billing.dto;

import java.math.BigDecimal;

public record InvoiceItemResponse(
        Long id,
        Long feeTypeId,
        String feeName,
        String calculationMethod,
        BigDecimal unitPrice,
        BigDecimal quantity,
        BigDecimal amount
) {}
