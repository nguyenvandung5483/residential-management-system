package com.bluemoon.modules.invoice.entity;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.fee.entity.FeePeriod;
import com.bluemoon.modules.user.entity.UserAccount;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

@Entity
@Table(name = "invoices")
public class Invoice {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "invoice_no", nullable = false, length = 40, updatable = false)
    private String invoiceNo;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apartment_id", nullable = false, updatable = false)
    private Apartment apartment;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id", nullable = false, updatable = false)
    private Household household;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fee_period_id", nullable = false, updatable = false)
    private FeePeriod feePeriod;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "responsible_user_id", nullable = false, updatable = false)
    private UserAccount responsibleUser;
    @Column(name = "apartment_code_snapshot", nullable = false, length = 32, updatable = false)
    private String apartmentCodeSnapshot;
    @Column(name = "apartment_area_snapshot", nullable = false, precision = 10, scale = 2, updatable = false)
    private BigDecimal apartmentAreaSnapshot;
    @Column(name = "payer_name_snapshot", nullable = false, length = 120, updatable = false)
    private String payerNameSnapshot;
    @Column(name = "total_amount", nullable = false, precision = 18, scale = 0)
    private BigDecimal totalAmount;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private InvoiceStatus status = InvoiceStatus.UNPAID;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "issued_by", nullable = false, updatable = false)
    private UserAccount issuedBy;
    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt;

    protected Invoice() {}
    /** Stores supplied snapshots only; issuance and total calculation belong to later tasks. */
    public Invoice(String invoiceNo, Apartment apartment, Household household, FeePeriod feePeriod,
                   UserAccount responsibleUser, String apartmentCodeSnapshot, BigDecimal apartmentAreaSnapshot,
                   String payerNameSnapshot, BigDecimal totalAmount, UserAccount issuedBy, Instant issuedAt) {
        this.invoiceNo = invoiceNo; this.apartment = apartment; this.household = household;
        this.feePeriod = feePeriod; this.responsibleUser = responsibleUser;
        this.apartmentCodeSnapshot = apartmentCodeSnapshot;
        this.apartmentAreaSnapshot = apartmentAreaSnapshot.setScale(2, RoundingMode.UNNECESSARY);
        this.payerNameSnapshot = payerNameSnapshot;
        this.totalAmount = totalAmount.setScale(0, RoundingMode.UNNECESSARY);
        this.issuedBy = issuedBy; this.issuedAt = issuedAt;
    }
    /** PaymentCompletionService owns the locked, atomic receipt + status transition. */
    public void markPaid() {
        if (status != InvoiceStatus.UNPAID) throw new IllegalStateException("Invoice is already paid");
        status = InvoiceStatus.PAID;
    }
    public void recalculateTotal(BigDecimal newTotal) {
        if (status != InvoiceStatus.UNPAID) throw new IllegalStateException("Cannot update total amount of a paid invoice");
        this.totalAmount = newTotal.setScale(0, RoundingMode.UNNECESSARY);
    }
    public Long getId() { return id; }
    public String getInvoiceNo() { return invoiceNo; }
    public Apartment getApartment() { return apartment; }
    public Household getHousehold() { return household; }
    public FeePeriod getFeePeriod() { return feePeriod; }
    public UserAccount getResponsibleUser() { return responsibleUser; }
    public String getApartmentCodeSnapshot() { return apartmentCodeSnapshot; }
    public BigDecimal getApartmentAreaSnapshot() { return apartmentAreaSnapshot; }
    public String getPayerNameSnapshot() { return payerNameSnapshot; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public InvoiceStatus getStatus() { return status; }
    public UserAccount getIssuedBy() { return issuedBy; }
    public Instant getIssuedAt() { return issuedAt; }
}
