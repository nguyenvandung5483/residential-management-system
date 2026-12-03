package com.bluemoon.modules.receipt.dto;

import com.bluemoon.modules.receipt.entity.PaymentMethod;
import java.time.Instant;
import java.util.List;

/** Internal service contract invoked inside a caller's transaction by Phase 13 voluntary contributions. */
public record CreateDonationReceiptCommand(
        Long donationCampaignId,
        Long householdId,
        String titleSnapshot,
        List<ReceiptItemSnapshot> itemsSnapshot,
        long amount,
        PaymentMethod paymentMethod,
        Long confirmedByUserId,
        String paymentChannel,
        Instant paidAt,
        String note) {
}
