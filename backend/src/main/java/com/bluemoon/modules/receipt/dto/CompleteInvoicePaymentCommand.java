package com.bluemoon.modules.receipt.dto;

import com.bluemoon.modules.receipt.entity.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;

/** Internal trusted command; never bind a resident request/callback directly to this contract.
 * QR callers must first verify a successful real bank transaction, not a QR session/webhook ID.
 * All fields must remain stable on retries. requestId identifies one physical cash collection.
 */
public record CompleteInvoicePaymentCommand(
        Long invoiceId, BigDecimal amount, PaymentMethod paymentMethod,
        String requestId, String paymentChannel, String sourceTransactionId,
        String payerName, Instant paidAt, String note) {}
