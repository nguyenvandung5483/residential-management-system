package com.bluemoon.modules.fee.service;

import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.entity.FeePeriodType;
import com.bluemoon.modules.fee.repository.*;
import com.bluemoon.modules.utility.repository.UtilityMeterReadingRepository;
import com.bluemoon.security.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

/** Phase 11 integration boundary only. No HTTP endpoint or invoice generation here. */
@Service
public class FeePeriodPricingService {
    private final FeePeriodRepository periods;
    private final PeriodFeeItemRepository items;
    private final AdminWriteGuard writes;
    private final FeeTypeRepository fees;
    private final EntityManager entities;
    private final UtilityMeterReadingRepository readings;
    public FeePeriodPricingService(FeePeriodRepository periods, PeriodFeeItemRepository items, AdminWriteGuard writes, FeeTypeRepository fees, EntityManager entities, UtilityMeterReadingRepository readings) {
        this.periods = periods; this.items = items; this.writes = writes; this.fees = fees; this.entities = entities; this.readings = readings;
    }

    /** Caller must create its invoice and snapshots in this SAME transaction; any failure rolls back the lock timestamp too. */
    @Transactional(propagation = Propagation.MANDATORY)
    public FeePeriodDetailResponse lockForIssuance(SessionUser actor, Long id) {
        writes.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được khóa đơn giá để phát hành");
        var period = periods.findLockedById(id).orElseThrow(FeePeriodRules::notFound);
        entities.refresh(period, LockModeType.PESSIMISTIC_WRITE);
        FeePeriodRules.requireOpen(period);
        // Locking reads are essential even if the caller already opened a MySQL REPEATABLE READ snapshot.
        var prices = items.findLockedItems(id);
        if (period.getPeriodType() == FeePeriodType.UTILITY) {
            if (readings.countByFeePeriodId(id) == 0) {
                throw FeePeriodRules.error(HttpStatus.UNPROCESSABLE_ENTITY, "UTILITY_READINGS_EMPTY", "Đợt thu Điện – Nước chưa có chỉ số nào được nhập từ Excel");
            }
        } else {
            if (prices.isEmpty()) throw FeePeriodRules.error(HttpStatus.UNPROCESSABLE_ENTITY, "FEE_PERIOD_PRICING_EMPTY", "Đợt thu phí chưa có đơn giá");
            if (period.getPeriodType() == FeePeriodType.MONTHLY_GENERAL
                    && !prices.stream().map(i->i.getFeeType().getCode()).collect(java.util.stream.Collectors.toSet()).containsAll(java.util.Set.of("SERVICE","MANAGEMENT")))
                throw FeePeriodRules.error(HttpStatus.UNPROCESSABLE_ENTITY,"FEE_PERIOD_PRICING_INCOMPLETE","Đợt thu tổng hợp phải có cả Phí quản lý và Phí dịch vụ trước khi bắt đầu");
        }
        for (var price : prices) {
            entities.refresh(price, LockModeType.PESSIMISTIC_WRITE);
            if (price.getUnitPrice() == null || price.getUnitPrice().signum() <= 0) {
                throw FeePeriodRules.error(HttpStatus.UNPROCESSABLE_ENTITY, "FEE_PERIOD_PRICE_MISSING",
                        "Chưa nhập đơn giá cho khoản phí: " + price.getFeeName() + ". Vui lòng nhập giá hoặc xóa khoản phí trước khi bắt đầu thu.");
            }
            var fee = fees.findLockedById(price.getFeeType().getId()).orElseThrow();
            entities.refresh(fee, LockModeType.PESSIMISTIC_WRITE);
        }
        period.lockPricing(Instant.now());
        periods.flush();
        return new FeePeriodDetailResponse(FeePeriodResponse.from(period), prices.stream().map(PeriodFeeItemResponse::from).toList());
    }
}
