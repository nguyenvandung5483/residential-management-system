package com.bluemoon.modules.utility.dto;

import java.math.BigDecimal;
import java.util.List;

public record UtilityPreviewResponse(
        boolean valid,
        List<RowIssue> errors,
        List<RowIssue> warnings,
        List<PreviewRow> previewRows,
        BigDecimal totalElectricityAmount,
        BigDecimal totalWaterAmount,
        BigDecimal grandTotalAmount
) {
    public record RowIssue(
            int rowNumber,
            String apartmentCode,
            String message
    ) {}

    public record PreviewRow(
            int rowNumber,
            String apartmentId,
            String apartmentCode,
            String householdId,
            String headName,
            BigDecimal electricityPrevious,
            BigDecimal electricityCurrent,
            BigDecimal electricityConsumption,
            boolean electricityMeterReset,
            BigDecimal electricityAmount,
            UtilityTierBreakdown electricityBreakdown,
            BigDecimal waterPrevious,
            BigDecimal waterCurrent,
            BigDecimal waterConsumption,
            boolean waterMeterReset,
            BigDecimal waterAmount,
            UtilityTierBreakdown waterBreakdown,
            BigDecimal totalAmount,
            String note
    ) {}
}
