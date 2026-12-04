package com.bluemoon.modules.invoice.entity;

import com.bluemoon.modules.fee.entity.FeeType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Entity
@Table(name = "invoice_items")
public class InvoiceItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false, updatable = false)
    private Invoice invoice;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fee_type_id", nullable = false, updatable = false)
    private FeeType feeType;
    @Column(name = "fee_name_snapshot", nullable = false, length = 120, updatable = false)
    private String feeNameSnapshot;
    @Column(name = "unit_snapshot", nullable = false, length = 32, updatable = false)
    private String unitSnapshot;
    @Column(name = "area_snapshot", nullable = false, precision = 10, scale = 2, updatable = false)
    private BigDecimal areaSnapshot;
    @Column(name = "unit_price_snapshot", nullable = false, precision = 15, scale = 2, updatable = false)
    private BigDecimal unitPriceSnapshot;
    @Column(nullable = false, precision = 18, scale = 0, updatable = false)
    private BigDecimal amount;

    protected InvoiceItem() {}
    /** No amount calculation or rounding: callers must supply an exact whole-dong amount. */
    public InvoiceItem(Invoice invoice, FeeType feeType, String feeNameSnapshot, String unitSnapshot,
                       BigDecimal areaSnapshot, BigDecimal unitPriceSnapshot, BigDecimal amount) {
        this.invoice = invoice; this.feeType = feeType; this.feeNameSnapshot = feeNameSnapshot;
        this.unitSnapshot = unitSnapshot;
        this.areaSnapshot = areaSnapshot.setScale(2, RoundingMode.UNNECESSARY);
        this.unitPriceSnapshot = unitPriceSnapshot.setScale(2, RoundingMode.UNNECESSARY);
        this.amount = amount.setScale(0, RoundingMode.UNNECESSARY);
    }
    public Long getId() { return id; }
    public Invoice getInvoice() { return invoice; }
    public FeeType getFeeType() { return feeType; }
    public String getFeeNameSnapshot() { return feeNameSnapshot; }
    public String getUnitSnapshot() { return unitSnapshot; }
    public BigDecimal getAreaSnapshot() { return areaSnapshot; }
    public BigDecimal getUnitPriceSnapshot() { return unitPriceSnapshot; }
    public BigDecimal getAmount() { return amount; }
}
