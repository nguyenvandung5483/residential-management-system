package com.bluemoon.modules.report.dto;

import java.time.LocalDate;
import java.util.List;

public record DonationReportResponse(
        LocalDate fromDate,
        LocalDate toDate,
        String status,
        String totalAmount,
        long distinctHouseholdCount,
        long donationCount,
        long campaignCount,
        List<CampaignRow> campaigns
) {
    public record CampaignRow(
            String id,
            String code,
            String name,
            LocalDate startsOn,
            LocalDate endsOn,
            String status,
            String totalAmount,
            long distinctHouseholdCount,
            long donationCount
    ) {}
}
