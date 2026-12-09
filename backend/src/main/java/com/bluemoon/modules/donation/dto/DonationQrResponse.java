package com.bluemoon.modules.donation.dto;

public record DonationQrResponse(
        String campaignId,
        String campaignCode,
        String campaignName,
        String householdId,
        String apartmentCode,
        String bankId,
        String accountNo,
        String accountName,
        long amount,
        String transferContent,
        String qrUrl,
        String mockPayload,
        boolean mockEnabled) {
}
