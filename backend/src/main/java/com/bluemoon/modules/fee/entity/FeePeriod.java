package com.bluemoon.modules.fee.entity;

import com.bluemoon.modules.user.entity.UserAccount;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "fee_periods")
public class FeePeriod {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, updatable = false, columnDefinition = "smallint")
    private int year;
    @Column(nullable = false, updatable = false, columnDefinition = "tinyint")
    private int month;
    @Column(nullable=false,length=150) private String name;
    @Column(length=500) private String description;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private FeePeriodStatus status = FeePeriodStatus.OPEN;
    @Column(name = "pricing_locked_at")
    private Instant pricingLockedAt;
    @Column(name = "closed_at")
    private Instant closedAt;
    @Column(name = "collection_started_at")
    private Instant collectionStartedAt;
    @Column(name = "collection_paused", nullable = false)
    private boolean collectionPaused;
    public boolean isCollectionPaused() { return collectionPaused; }
    public void setCollectionPaused(boolean paused) { collectionPaused = paused; }
    @Column(name = "expected_end_date")
    private LocalDate expectedEndDate;
    @Column(name="due_date") private LocalDate dueDate;
    @Column(name = "timing_revision", nullable = false)
    private long timingRevision;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false, updatable = false)
    private UserAccount createdBy;
    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Enumerated(EnumType.STRING) @Column(name = "period_type", nullable = false, updatable = false)
    private FeePeriodType periodType = FeePeriodType.MONTHLY_GENERAL;
    @Column(name="billing_version",nullable=false,updatable=false)
    private int billingVersion = 2;
    public boolean isHouseholdMonthlyBilling() { return billingVersion >= 2; }
    public int getBillingVersion() { return billingVersion; }
    public FeePeriodType getPeriodType() { return periodType == null ? FeePeriodType.MONTHLY_GENERAL : periodType; }
    protected FeePeriod() {}
    public FeePeriod(int year, int month, UserAccount createdBy) { this(year, month, createdBy, FeePeriodType.MONTHLY_GENERAL); }
    public FeePeriod(int year, int month, UserAccount createdBy, FeePeriodType periodType) {
        this.year = year;
        this.month = month;
        this.createdBy = createdBy;
        this.periodType = periodType == null ? FeePeriodType.MONTHLY_GENERAL : periodType;
        this.name = defaultName(year, month, this.periodType);
    }
    public static String defaultName(int year,int month) { return defaultName(year, month, FeePeriodType.MONTHLY_GENERAL); }
    public static String defaultName(int year, int month, FeePeriodType periodType) {
        FeePeriodType resolved = periodType == null ? FeePeriodType.MONTHLY_GENERAL : periodType;
        return switch (resolved) {
            case UTILITY -> String.format(java.util.Locale.ROOT, "Thu tiền Điện – Nước tháng %02d/%04d", month, year);
            case SPECIAL -> String.format(java.util.Locale.ROOT, "Đợt thu riêng tháng %02d/%04d", month, year);
            case MONTHLY_GENERAL -> String.format(java.util.Locale.ROOT, "Thu phí chung cư tháng %02d/%04d", month, year);
        };
    }
    public void updateMetadata(String name,String description) { this.name=name;this.description=description; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public void close(Instant now) { if (status == FeePeriodStatus.OPEN) { status = FeePeriodStatus.CLOSED; collectionPaused = false; closedAt = now.truncatedTo(java.time.temporal.ChronoUnit.MICROS); } }
    public void lockPricing(Instant now) { if (pricingLockedAt == null) pricingLockedAt = now.truncatedTo(java.time.temporal.ChronoUnit.MICROS); }
    public void startCollection(Instant now) { if(collectionStartedAt==null) collectionStartedAt=now.truncatedTo(java.time.temporal.ChronoUnit.MICROS); }
    public void initializeDates(LocalDate due,LocalDate end) { dueDate=due;expectedEndDate=end; }
    public void changeDates(LocalDate due,LocalDate end) { dueDate=due;expectedEndDate=end;timingRevision++; }
    public LocalDate getDueDate() { return dueDate; }
    public Instant getCollectionStartedAt() { return collectionStartedAt; }
    public LocalDate getExpectedEndDate() { return expectedEndDate; }
    public long getTimingRevision() { return timingRevision; }
    public Long getId() { return id; }
    public int getYear() { return year; }
    public int getMonth() { return month; }
    public FeePeriodStatus getStatus() { return status; }
    public Instant getPricingLockedAt() { return pricingLockedAt; }
    public Instant getClosedAt() { return closedAt; }
    public UserAccount getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
