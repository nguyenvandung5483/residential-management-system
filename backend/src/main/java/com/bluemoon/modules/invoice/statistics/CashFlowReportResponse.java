package com.bluemoon.modules.invoice.statistics;

import java.time.LocalDate;
import java.util.List;

public record CashFlowReportResponse(
        LocalDate fromDate,
        LocalDate toDate,
        String totalCollected,
        String cashAmount,
        String qrAmount,
        long receiptCount,
        long cashCount,
        long qrCount,
        long openExceptionCount,
        List<DailyRow> dailyBreakdown
) {
    public record DailyRow(
            LocalDate date,
            String totalAmount,
            String cashAmount,
            String qrAmount,
            long receiptCount
    ) {}
}
