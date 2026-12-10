package com.bluemoon.modules.utility.entity;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.fee.entity.FeePeriod;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.user.entity.UserAccount;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

@Entity
@Table(name = "utility_meter_readings")
public class UtilityMeterReading {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fee_period_id", nullable = false, updatable = false)
    private FeePeriod feePeriod;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apartment_id", nullable = false, updatable = false)
    private Apartment apartment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id", nullable = false)
    private Household household;

    @Enumerated(EnumType.STRING)
    @Column(name = "utility_type", nullable = false, length = 20, updatable = false)
    private UtilityType utilityType;

    @Column(name = "previous_reading", nullable = false, precision = 12, scale = 2)
    private BigDecimal previousReading;

    @Column(name = "current_reading", nullable = false, precision = 12, scale = 2)
    private BigDecimal currentReading;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal consumption;

    @Column(name = "is_meter_reset", nullable = false)
    private boolean meterReset;

    @Column(length = 255)
    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by")
    private UserAccount recordedBy;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected UtilityMeterReading() {}

    public UtilityMeterReading(
            FeePeriod feePeriod,
            Apartment apartment,
            Household household,
            UtilityType utilityType,
            BigDecimal previousReading,
            BigDecimal currentReading,
            BigDecimal consumption,
            boolean meterReset,
            String note,
            UserAccount recordedBy,
            Instant recordedAt) {
        this.feePeriod = feePeriod;
        this.apartment = apartment;
        this.household = household;
        this.utilityType = utilityType;
        updateValues(household, previousReading, currentReading, consumption, meterReset, note, recordedBy, recordedAt);
    }

    public void updateValues(
            Household household,
            BigDecimal previousReading,
            BigDecimal currentReading,
            BigDecimal consumption,
            boolean meterReset,
            String note,
            UserAccount recordedBy,
            Instant recordedAt) {
        this.household = household;
        this.previousReading = previousReading.setScale(2, RoundingMode.HALF_UP);
        this.currentReading = currentReading.setScale(2, RoundingMode.HALF_UP);
        this.consumption = consumption.setScale(2, RoundingMode.HALF_UP);
        this.meterReset = meterReset;
        this.note = note;
        this.recordedBy = recordedBy;
        this.recordedAt = recordedAt;
    }

    public Long getId() { return id; }
    public FeePeriod getFeePeriod() { return feePeriod; }
    public Apartment getApartment() { return apartment; }
    public Household getHousehold() { return household; }
    public UtilityType getUtilityType() { return utilityType; }
    public BigDecimal getPreviousReading() { return previousReading; }
    public BigDecimal getCurrentReading() { return currentReading; }
    public BigDecimal getConsumption() { return consumption; }
    public boolean isMeterReset() { return meterReset; }
    public String getNote() { return note; }
    public UserAccount getRecordedBy() { return recordedBy; }
    public Instant getRecordedAt() { return recordedAt; }
}
