package com.bluemoon.modules.utility.dto;

import com.bluemoon.modules.utility.entity.UtilityTariff;
import com.bluemoon.modules.utility.entity.UtilityType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record UtilityTariffResponse(
        UtilityType utilityType,
        String label,
        String unit,
        BigDecimal vatRate,
        BigDecimal envFeeRate,
        LocalDate effectiveFrom,
        List<TierDto> tiers
) {
    public record TierDto(
            Long id,
            int tierOrder,
            BigDecimal fromValue,
            BigDecimal toValue,
            BigDecimal unitPrice
    ) {
        public static TierDto from(UtilityTariff t) {
            return new TierDto(t.getId(), t.getTierOrder(), t.getFromValue(), t.getToValue(), t.getUnitPrice());
        }
    }

    public static UtilityTariffResponse from(UtilityType type, List<UtilityTariff> rows) {
        BigDecimal vat = rows.isEmpty() ? BigDecimal.ZERO : rows.get(0).getVatRate();
        BigDecimal env = rows.isEmpty() ? BigDecimal.ZERO : rows.get(0).getEnvFeeRate();
        LocalDate effective = rows.isEmpty() ? null : rows.get(0).getEffectiveFrom();
        return new UtilityTariffResponse(
                type,
                type.displayName(),
                type.unit(),
                vat,
                env,
                effective,
                rows.stream().map(TierDto::from).toList());
    }
}
