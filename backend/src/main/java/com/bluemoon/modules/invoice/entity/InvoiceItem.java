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
    @Column(name = "unit_snapshot", nullable = false, length = 32)
    private String unitSnapshot;
    @Column(name = "area_snapshot", nullable = false, precision = 10, scale = 2, updatable = false)
    private BigDecimal areaSnapshot;
    @Enumerated(EnumType.STRING)
    @Column(name="calculation_method_snapshot",nullable=false,updatable=false)
    private com.bluemoon.modules.fee.entity.CalculationMethod calculationMethodSnapshot = com.bluemoon.modules.fee.entity.CalculationMethod.BY_AREA;
    @Column(name="quantity_snapshot",precision=10,scale=2)
    private BigDecimal quantitySnapshot;
    @Column(name = "unit_price_snapshot", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPriceSnapshot;
    @Column(nullable = false, precision = 18, scale = 0)
    private BigDecimal amount;
    @Column(name = "tier_breakdown_json", columnDefinition = "text")
    private String tierBreakdownJson;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name="vehicles_snapshot",columnDefinition="json",updatable=false)
    private java.util.List<com.bluemoon.modules.invoice.dto.VehicleChargeSnapshot> vehiclesSnapshot;
    public java.util.List<com.bluemoon.modules.invoice.dto.VehicleChargeSnapshot> getVehiclesSnapshot() {
        return vehiclesSnapshot==null?java.util.List.of():java.util.List.copyOf(vehiclesSnapshot);
    }
    public void snapshotVehicles(java.util.List<com.bluemoon.modules.invoice.dto.VehicleChargeSnapshot> vehicles) {
        if(id!=null)throw new IllegalStateException("Issued invoice snapshots are immutable");
        vehiclesSnapshot=java.util.List.copyOf(vehicles);
    }
    protected InvoiceItem() {}
    /** No amount calculation or rounding: callers must supply an exact whole-dong amount. */
    public InvoiceItem(Invoice invoice, FeeType feeType, String feeNameSnapshot, String unitSnapshot,
                       BigDecimal areaSnapshot, BigDecimal unitPriceSnapshot, BigDecimal amount) {
        this.invoice = invoice; this.feeType = feeType; this.feeNameSnapshot = feeNameSnapshot;
        this.unitSnapshot = unitSnapshot;
        this.areaSnapshot = areaSnapshot.setScale(2, RoundingMode.UNNECESSARY);
        this.quantitySnapshot = this.areaSnapshot;
        this.unitPriceSnapshot = unitPriceSnapshot.setScale(2, RoundingMode.UNNECESSARY);
        this.amount = amount.setScale(0, RoundingMode.UNNECESSARY);
    }
    public Long getId() { return id; }
    public InvoiceItem(Invoice invoice, FeeType feeType, String name, String unit, BigDecimal area,
            BigDecimal price, BigDecimal amount, com.bluemoon.modules.fee.entity.CalculationMethod method, BigDecimal quantity) {
        this(invoice,feeType,name,unit,area,price,amount);
        this.calculationMethodSnapshot=method;
        this.quantitySnapshot=quantity.setScale(2,RoundingMode.UNNECESSARY);
    }
    public InvoiceItem(Invoice invoice, FeeType feeType, String name, String unit, BigDecimal area,
            BigDecimal price, BigDecimal amount, com.bluemoon.modules.fee.entity.CalculationMethod method,
            BigDecimal quantity, String tierBreakdownJson) {
        this(invoice, feeType, name, unit, area, price, amount, method, quantity);
        this.tierBreakdownJson = tierBreakdownJson;
    }
    public void updateMeterSnapshot(String unitSnapshot, BigDecimal unitPriceSnapshot, BigDecimal quantitySnapshot,
            BigDecimal amount, String tierBreakdownJson) {
        if (this.calculationMethodSnapshot != com.bluemoon.modules.fee.entity.CalculationMethod.BY_METER) {
            throw new IllegalStateException("Only BY_METER items can be updated from meter readings");
        }
        this.unitSnapshot = unitSnapshot;
        this.unitPriceSnapshot = unitPriceSnapshot.setScale(2, RoundingMode.UNNECESSARY);
        this.quantitySnapshot = quantitySnapshot.setScale(2, RoundingMode.UNNECESSARY);
        this.amount = amount.setScale(0, RoundingMode.UNNECESSARY);
        this.tierBreakdownJson = tierBreakdownJson;
    }
    public String getTierBreakdownJson() { return tierBreakdownJson; }
    public com.bluemoon.modules.fee.entity.CalculationMethod getCalculationMethodSnapshot() { return calculationMethodSnapshot; }
    public BigDecimal getQuantitySnapshot() { return quantitySnapshot==null?areaSnapshot:quantitySnapshot; }
    public Invoice getInvoice() { return invoice; }
    public FeeType getFeeType() { return feeType; }
    public String getFeeNameSnapshot() { return feeNameSnapshot; }
    public String getUnitSnapshot() { return unitSnapshot; }
    public BigDecimal getAreaSnapshot() { return areaSnapshot; }
    public BigDecimal getUnitPriceSnapshot() { return unitPriceSnapshot; }
    public BigDecimal getAmount() { return amount; }
}
