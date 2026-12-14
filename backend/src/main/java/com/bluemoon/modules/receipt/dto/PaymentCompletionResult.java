package com.bluemoon.modules.receipt.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentCompletionResult(Long receiptId, String receiptCode, Long invoiceId,
        BigDecimal amount, Instant paidAt, boolean replay) {}
