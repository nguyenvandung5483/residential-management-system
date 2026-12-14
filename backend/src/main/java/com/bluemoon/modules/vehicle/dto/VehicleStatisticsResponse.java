package com.bluemoon.modules.vehicle.dto;

import java.math.BigDecimal;

public record VehicleStatisticsResponse(
        long totalActive,
        long motorbikeActive,
        long carActive,
        BigDecimal parkingFeeTotal,
        BigDecimal parkingFeePaid,
        BigDecimal parkingFeeUnpaid) {}
