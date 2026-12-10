package com.bluemoon.modules.utility.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

@Entity
@Table(name = "utility_tariffs")
public class UtilityTariff {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "utility_type", nullable = false, length = 20)
    private UtilityType utilityType;

    @Column(name = "tier_order", nullable = false)
    private int tierOrder;

    @Column(name = "from_value", nullable = false, precision = 12, scale = 2)
    private BigDecimal fromValue;

    @Column(name = "to_value", precision = 12, scale = 2)
    private BigDecimal toValue;

    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "vat_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal vatRate;

    @Column(name = "env_fee_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal envFeeRate;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected UtilityTariff() {}

    public UtilityTariff(
            UtilityType utilityType,
            int tierOrder,
            BigDecimal fromValue,
            BigDecimal toValue,
            BigDecimal unitPrice,
            BigDecimal vatRate,
            BigDecimal envFeeRate,
            LocalDate effectiveFrom,
            LocalDate effectiveTo) {
        this.utilityType = utilityType;
        this.tierOrder = tierOrder;
        this.fromValue = fromValue.setScale(2, RoundingMode.HALF_UP);
        this.toValue = toValue == null ? null : toValue.setScale(2, RoundingMode.HALF_UP);
        this.unitPrice = unitPrice.setScale(2, RoundingMode.HALF_UP);
        this.vatRate = vatRate.setScale(2, RoundingMode.HALF_UP);
        this.envFeeRate = envFeeRate.setScale(2, RoundingMode.HALF_UP);
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.active = true;
    }

    public void deactivate(LocalDate endDate) {
        this.active = false;
        if (this.effectiveTo == null && endDate != null && !endDate.isBefore(this.effectiveFrom)) {
            this.effectiveTo = endDate;
        }
    }

    public Long getId() { return id; }
    public UtilityType getUtilityType() { return utilityType; }
    public int getTierOrder() { return tierOrder; }
    public BigDecimal getFromValue() { return fromValue; }
    public BigDecimal getToValue() { return toValue; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getVatRate() { return vatRate; }
    public BigDecimal getEnvFeeRate() { return envFeeRate; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public boolean isActive() { return active; }
}
