package com.bluemoon.modules.receipt.entity;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.receipt.dto.ReceiptItemSnapshot;
import com.bluemoon.modules.user.entity.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Immutable
@Table(name = "receipts")
public class Receipt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "receipt_code", nullable = false, updatable = false, unique = true, length = 32)
    private String receiptCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "receipt_type", nullable = false, updatable = false)
    private ReceiptType receiptType;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, updatable = false)
    private PaymentMethod paymentMethod;

    @Column(name = "invoice_id", updatable = false, unique = true)
    private Long invoiceId;

    @Column(name = "donation_campaign_id", updatable = false)
    private Long donationCampaignId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id", nullable = false, updatable = false)
    private Household household;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apartment_id", nullable = false, updatable = false)
    private Apartment apartment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payer_user_id", updatable = false)
    private UserAccount payerUser;

    @Column(name = "payer_name_snapshot", nullable = false, updatable = false, length = 120)
    private String payerNameSnapshot;

    @Column(name = "apartment_code_snapshot", nullable = false, updatable = false, length = 32)
    private String apartmentCodeSnapshot;

    @Column(name = "title_snapshot", nullable = false, updatable = false, length = 200)
    private String titleSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "items_snapshot", updatable = false, columnDefinition = "json")
    private List<ReceiptItemSnapshot> itemsSnapshot;

    @Column(nullable = false, updatable = false, precision = 18, scale = 0)
    private java.math.BigDecimal amount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "confirmed_by", updatable = false)
    private UserAccount confirmedBy;

    @Column(name = "confirmed_by_name_snapshot", updatable = false, length = 120)
    private String confirmedByNameSnapshot;

    @Column(name = "payment_channel", updatable = false, length = 64)
    private String paymentChannel;

    @Column(name = "paid_at", nullable = false, updatable = false)
    private Instant paidAt;

    @Column(updatable = false, length = 500)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "request_id", nullable = false, updatable = false, length = 100)
    private String requestId;
    @Column(name = "source_transaction_id", updatable = false, length = 100)
    private String sourceTransactionId;

    protected Receipt() {}

    public Receipt(
            String receiptCode,
            ReceiptType receiptType,
            PaymentMethod paymentMethod,
            Long invoiceId,
            Long donationCampaignId,
            Household household,
            Apartment apartment,
            UserAccount payerUser,
            String payerNameSnapshot,
            String apartmentCodeSnapshot,
            String titleSnapshot,
            List<ReceiptItemSnapshot> itemsSnapshot,
            long amount,
            UserAccount confirmedBy,
            String paymentChannel,
            Instant paidAt,
            String note, String requestId, String sourceTransactionId) {
        this.receiptCode = receiptCode;
        this.receiptType = receiptType;
        this.paymentMethod = paymentMethod;
        this.invoiceId = invoiceId;
        this.donationCampaignId = donationCampaignId;
        this.household = household;
        this.apartment = apartment;
        this.payerUser = payerUser;
        this.payerNameSnapshot = payerNameSnapshot;
        this.apartmentCodeSnapshot = apartmentCodeSnapshot;
        this.titleSnapshot = titleSnapshot;
        this.itemsSnapshot = itemsSnapshot == null ? List.of() : List.copyOf(itemsSnapshot);
        this.amount = java.math.BigDecimal.valueOf(amount);
        this.confirmedBy = confirmedBy;
        this.confirmedByNameSnapshot = confirmedBy == null ? null : confirmedBy.getFullName();
        this.paymentChannel = paymentChannel;
        this.paidAt = paidAt;
        this.note = note;
        this.requestId = requestId;
        this.sourceTransactionId = sourceTransactionId;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.paidAt == null) {
            this.paidAt = now;
        } else {
            this.paidAt = this.paidAt.truncatedTo(ChronoUnit.MICROS);
        }
    }

    public String getRequestId() { return requestId; }
    public String getSourceTransactionId() { return sourceTransactionId; }
    public Long getId() { return id; }
    public String getReceiptCode() { return receiptCode; }
    public ReceiptType getReceiptType() { return receiptType; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public Long getInvoiceId() { return invoiceId; }
    public Long getDonationCampaignId() { return donationCampaignId; }
    public Household getHousehold() { return household; }
    public Apartment getApartment() { return apartment; }
    public UserAccount getPayerUser() { return payerUser; }
    public String getPayerNameSnapshot() { return payerNameSnapshot; }
    public String getApartmentCodeSnapshot() { return apartmentCodeSnapshot; }
    public String getTitleSnapshot() { return titleSnapshot; }
    public List<ReceiptItemSnapshot> getItemsSnapshot() { return itemsSnapshot; }
    public long getAmount() { return amount.longValueExact(); }
    public UserAccount getConfirmedBy() { return confirmedBy; }
    public String getConfirmedByNameSnapshot() { return confirmedByNameSnapshot; }
    public String getPaymentChannel() { return paymentChannel; }
    public Instant getPaidAt() { return paidAt; }
    public String getNote() { return note; }
    public Instant getCreatedAt() { return createdAt; }
}
