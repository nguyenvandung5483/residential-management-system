package com.bluemoon.modules.fee.dto;

import com.bluemoon.modules.fee.entity.CalculationMethod;
import com.bluemoon.modules.fee.entity.FeeType;
import java.time.Instant;

public record FeeTypeResponse(String id, String code, String name, String description,
        CalculationMethod calculationMethod, boolean active, Instant createdAt, Instant updatedAt,
        String unit, String defaultUnitPrice) {
    public static FeeTypeResponse from(FeeType fee) {
        return new FeeTypeResponse(fee.getId().toString(), fee.getCode(), fee.getName(), fee.getDescription(),
                fee.getCalculationMethod(), fee.isActive(), fee.getCreatedAt(), fee.getUpdatedAt(),
                fee.getUnit(), fee.getDefaultUnitPrice()==null?null:fee.getDefaultUnitPrice().toPlainString());
    }
}
