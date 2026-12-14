package com.bluemoon.modules.receipt.dto;

import com.bluemoon.modules.receipt.entity.PaymentMethod;
import java.time.Instant;
import java.util.List;

/** Internal service contract invoked inside a caller's transaction by Phase 11-12 invoice settlement. */
public record CreateInvoiceReceiptCommand(
        Long invoiceId,
        Long householdId,
        Long apartmentId,
        Long payerUserId,
        String payerNameSnapshot,
        String apartmentCodeSnapshot,
        String titleSnapshot,
        List<ReceiptItemSnapshot> itemsSnapshot,
        long amount,
        PaymentMethod paymentMethod,
        Long confirmedByUserId,
        String paymentChannel,
        Instant paidAt,
        String note) {
}
