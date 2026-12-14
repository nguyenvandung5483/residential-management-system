package com.bluemoon.modules.report.dto;

import com.bluemoon.modules.invoice.statistics.InvoiceStatisticsResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record DashboardResponse(
        String role,
        String scope,
        LocalDate asOfDate,
        ManagementOverview management,
        ResidentOverview resident
) {
    public record ManagementOverview(
            long pendingRequests,
            long overallOverdueCount,
            long notStartedPeriods,
            long openReconciliationCount,
            ResidencyReportResponse.ApartmentsSummary apartments,
            ResidencySnapshot residency,
            InvoiceStatisticsResponse.Totals monthlyInvoices,
            MonthlyCashFlow monthlyCashFlow,
            MonthlyDonations monthlyDonations,
            List<ResidencyReportResponse.RecentEventRow> recentEvents
    ) {}

    public record ResidencySnapshot(
            long residingHouseholds,
            long activeResidents,
            long activeRegistrations,
            long temporaryAbsenceCount
    ) {}

    public record MonthlyCashFlow(
            LocalDate fromDate,
            LocalDate toDate,
            String totalCollected,
            String cashAmount,
            String qrAmount,
            long receiptCount
    ) {}

    public record MonthlyDonations(
            String totalAmount,
            long distinctHouseholdCount,
            long donationCount,
            long openCampaignCount
    ) {}

    public record ResidentOverview(
            boolean hasActiveHousehold,
            String householdId,
            String apartmentCode,
            LocalDate moveInDate,
            long activeMemberCount,
            long activeRegistrationCount,
            long pendingRequestCount,
            long unpaidInvoiceCount,
            String unpaidInvoiceAmount,
            long overdueInvoiceCount,
            String overdueInvoiceAmount,
            long openCampaignCount,
            List<RecentReceiptRow> recentReceipts
    ) {}

    public record RecentReceiptRow(
            String id,
            String receiptCode,
            String receiptType,
            String paymentMethod,
            String title,
            String amount,
            Instant paidAt
    ) {}
}
