package com.bluemoon.modules.fee.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

@Entity
@Table(name = "period_fee_items")
public class PeriodFeeItem {
    public static final String UNIT = "VND/M2/MONTH";
    public static final String VEHICLE_UNIT = "VND/VEHICLE/MONTH";
    public static final String HOUSEHOLD_UNIT = "VND/HOUSEHOLD";
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fee_period_id", nullable = false, updatable = false)
    private FeePeriod period;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fee_type_id", nullable = false, updatable = false)
    private FeeType feeType;
    @Column(nullable = false, length = 32, updatable = false)
    private String unit = UNIT;
    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;
    @Column(name = "custom_name", length = 150)
    private String customName;
    @Column(nullable=false) private boolean applicable=true;
    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PeriodFeeItem() {}
    public PeriodFeeItem(FeePeriod period, FeeType feeType, BigDecimal unitPrice) {
        this(period, feeType, unitPrice, null);
    }
    public PeriodFeeItem(FeePeriod period, FeeType feeType, BigDecimal unitPrice, String customName) {
        this.period = period; this.feeType = feeType; this.unit=feeType.getUnit(); updatePrice(unitPrice); this.customName = normalizeCustomName(customName);
    }
    public void updatePrice(BigDecimal price) { unitPrice = price == null ? null : price.setScale(2, RoundingMode.UNNECESSARY); }
    public String getFeeName() { return getEffectiveFeeName(); }
    public void updateName(String name) { customName = normalizeCustomName(name); }
    public void updateDetails(BigDecimal price, String customName) { updatePrice(price); this.customName = normalizeCustomName(customName); }
    public boolean isApplicable() { return applicable; }
    public void removeFromPeriod() { applicable=false; }
    public void reapply(BigDecimal price) { reapply(price, null); }
    public void reapply(BigDecimal price, String customName) { updatePrice(price); this.customName = normalizeCustomName(customName); applicable=true; }
    private static String normalizeCustomName(String value) { return value == null || value.isBlank() ? null : value.strip(); }
    public String getCustomName() { return customName; }
    public String getEffectiveFeeName() { return customName != null && !customName.isBlank() ? customName : feeType.getName(); }
    public Long getId() { return id; }
    public FeePeriod getPeriod() { return period; }
    public FeeType getFeeType() { return feeType; }
    public String getUnit() { return unit; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public Instant getCreatedAt() { return createdAt; }
}
