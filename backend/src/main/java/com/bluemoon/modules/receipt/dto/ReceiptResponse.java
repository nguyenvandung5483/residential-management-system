package com.bluemoon.modules.receipt.dto;

import com.bluemoon.modules.receipt.entity.Receipt;
import java.time.Instant;
import java.util.List;

public record ReceiptResponse(
        String id,
        String receiptCode,
        String receiptType,
        String paymentMethod,
        String invoiceId,
        String donationCampaignId,
        String householdId,
        String apartmentId,
        String apartmentCode,
        String payerUserId,
        String payerName,
        String title,
        List<ReceiptItemSnapshot> items,
        long amount,
        String confirmedById,
        String confirmedByName,
        String paymentChannel,
        Instant paidAt,
        String note,
        Instant createdAt) {

    public static ReceiptResponse from(Receipt receipt) {
        return new ReceiptResponse(
                String.valueOf(receipt.getId()),
                receipt.getReceiptCode(),
                receipt.getReceiptType().name(),
                receipt.getPaymentMethod().name(),
                receipt.getInvoiceId() == null ? null : String.valueOf(receipt.getInvoiceId()),
                receipt.getDonationCampaignId() == null ? null : String.valueOf(receipt.getDonationCampaignId()),
                String.valueOf(receipt.getHousehold().getId()),
                String.valueOf(receipt.getApartment().getId()),
                receipt.getApartmentCodeSnapshot(),
                receipt.getPayerUser() == null ? null : String.valueOf(receipt.getPayerUser().getId()),
                receipt.getPayerNameSnapshot(),
                receipt.getTitleSnapshot(),
                receipt.getItemsSnapshot() == null ? List.of() : List.copyOf(receipt.getItemsSnapshot()),
                receipt.getAmount(),
                receipt.getConfirmedBy() == null ? null : String.valueOf(receipt.getConfirmedBy().getId()),
                receipt.getConfirmedBy() == null ? null : receipt.getConfirmedBy().getFullName(),
                receipt.getPaymentChannel(),
                receipt.getPaidAt(),
                receipt.getNote(),
                receipt.getCreatedAt());
    }
}
