package com.bluemoon.modules.receipt.dto;

import java.time.Instant;

public record CashPaymentResponse(String invoiceId, String status, String receiptId,
        String receiptCode, String amount, Instant paidAt, boolean replay) {
    public static CashPaymentResponse from(PaymentCompletionResult r) {
        return new CashPaymentResponse(r.invoiceId().toString(),"PAID",r.receiptId().toString(),
                r.receiptCode(),r.amount().toPlainString(),r.paidAt(),r.replay());
    }
}
