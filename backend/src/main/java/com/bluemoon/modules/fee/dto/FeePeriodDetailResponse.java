package com.bluemoon.modules.fee.dto;

import java.util.List;

public record FeePeriodDetailResponse(FeePeriodResponse period, List<PeriodFeeItemResponse> items) {
    public FeePeriodDetailResponse { items = List.copyOf(items); }
}
