package com.bluemoon.modules.billing.dto;

import com.bluemoon.modules.billing.entity.InvoiceStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record InvoiceResponse(
        Long id,
        Long feePeriodId,
        String feePeriodName,
        int billingMonth,
        int billingYear,
        Long householdId,
        Long apartmentId,
        String apartmentCode,
        String recipientName,
        String recipientEmail,
        String paymentCode,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        InvoiceStatus status,
        LocalDate dueDate,
        Instant issuedAt,
        Instant paidAt,
        List<InvoiceItemResponse> items
) {}
