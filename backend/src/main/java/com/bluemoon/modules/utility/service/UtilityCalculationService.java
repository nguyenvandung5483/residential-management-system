package com.bluemoon.modules.utility.service;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.utility.dto.UtilityTierBreakdown;
import com.bluemoon.modules.utility.entity.UtilityTariff;
import com.bluemoon.modules.utility.entity.UtilityType;
import com.bluemoon.modules.utility.repository.UtilityTariffRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UtilityCalculationService {
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final UtilityTariffRepository tariffs;

    public UtilityCalculationService(UtilityTariffRepository tariffs) {
        this.tariffs = tariffs;
    }

    @Transactional(readOnly = true)
    public List<UtilityTariff> activeTiers(UtilityType type, LocalDate asOfDate) {
        LocalDate effectiveDate = asOfDate != null ? asOfDate : LocalDate.now(VIETNAM_ZONE);
        List<UtilityTariff> found = tariffs.findEffective(type, effectiveDate);
        if (found.isEmpty()) {
            found = tariffs.findByUtilityTypeAndActiveTrueOrderByTierOrderAscIdAsc(type);
        }
        if (found.isEmpty()) {
            throw new BusinessException(
                    HttpStatus.CONFLICT,
                    "UTILITY_TARIFF_MISSING",
                    "Chưa cấu hình biểu giá bậc thang cho " + type.displayName(),
                    Map.of());
        }
        return found;
    }

    public UtilityTierBreakdown calculate(
            UtilityType type,
            BigDecimal previousReading,
            BigDecimal currentReading,
            boolean meterReset,
            List<UtilityTariff> activeTiers) {
        BigDecimal prev = previousReading.setScale(2, RoundingMode.HALF_UP);
        BigDecimal curr = currentReading.setScale(2, RoundingMode.HALF_UP);
        BigDecimal consumption = meterReset ? curr : curr.subtract(prev).setScale(2, RoundingMode.HALF_UP);
        if (consumption.signum() < 0) {
            throw new BusinessException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "UTILITY_NEGATIVE_CONSUMPTION",
                    "Sản lượng tiêu thụ không được âm",
                    Map.of());
        }

        List<UtilityTariff> ordered = activeTiers.stream()
                .sorted(Comparator.comparingInt(UtilityTariff::getTierOrder))
                .toList();
        BigDecimal vatRate = ordered.get(0).getVatRate().setScale(2, RoundingMode.HALF_UP);
        BigDecimal envFeeRate = ordered.get(0).getEnvFeeRate().setScale(2, RoundingMode.HALF_UP);

        BigDecimal remaining = consumption;
        BigDecimal subtotal = BigDecimal.ZERO;
        List<UtilityTierBreakdown.TierLine> lines = new ArrayList<>();

        for (UtilityTariff tier : ordered) {
            if (remaining.signum() <= 0) {
                break;
            }
            BigDecimal tierQty;
            if (tier.getToValue() == null) {
                tierQty = remaining;
            } else {
                BigDecimal width = tier.getToValue().subtract(tier.getFromValue());
                if (width.signum() <= 0) {
                    throw new IllegalStateException("Invalid tariff range at tier " + tier.getTierOrder());
                }
                tierQty = remaining.min(width);
            }
            tierQty = tierQty.setScale(2, RoundingMode.HALF_UP);
            BigDecimal tierAmount = tierQty.multiply(tier.getUnitPrice()).setScale(0, RoundingMode.HALF_UP);
            subtotal = subtotal.add(tierAmount);
            lines.add(new UtilityTierBreakdown.TierLine(
                    tier.getTierOrder(),
                    tier.getFromValue(),
                    tier.getToValue(),
                    tierQty,
                    tier.getUnitPrice(),
                    tierAmount));
            remaining = remaining.subtract(tierQty);
        }

        BigDecimal envFeeAmount = subtotal.multiply(envFeeRate).divide(HUNDRED, 0, RoundingMode.HALF_UP);
        BigDecimal vatAmount = subtotal.multiply(vatRate).divide(HUNDRED, 0, RoundingMode.HALF_UP);
        BigDecimal totalAmount = subtotal.add(envFeeAmount).add(vatAmount);

        return new UtilityTierBreakdown(
                prev,
                curr,
                consumption,
                meterReset,
                lines,
                subtotal,
                vatRate,
                vatAmount,
                envFeeRate,
                envFeeAmount,
                totalAmount);
    }
}
