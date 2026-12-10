package com.bluemoon.modules.utility.dto;

import java.math.BigDecimal;
import java.util.List;

public record ConfirmUtilityReadingsResponse(
        int savedApartments,
        int createdInvoices,
        int updatedInvoices,
        BigDecimal totalElectricityAmount,
        BigDecimal totalWaterAmount,
        List<UtilityReadingRowResponse> readings
) {}
