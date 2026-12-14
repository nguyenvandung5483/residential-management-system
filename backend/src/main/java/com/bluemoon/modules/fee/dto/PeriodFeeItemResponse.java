package com.bluemoon.modules.fee.dto;

import com.bluemoon.modules.fee.entity.PeriodFeeItem;
import java.time.Instant;

public record PeriodFeeItemResponse(String id, String feeTypeId, String feeCode, String feeName, boolean feeActive,
        String unit, String unitPrice, Instant createdAt, com.bluemoon.modules.fee.entity.CalculationMethod calculationMethod, String customName) {
    public static PeriodFeeItemResponse from(PeriodFeeItem item) {
        var fee = item.getFeeType();
        return new PeriodFeeItemResponse(item.getId().toString(), fee.getId().toString(), fee.getCode(), item.getEffectiveFeeName(),
                fee.isActive(), item.getUnit(), item.getUnitPrice() == null ? null : item.getUnitPrice().toPlainString(), item.getCreatedAt(), fee.getCalculationMethod(), item.getCustomName());
    }
}
