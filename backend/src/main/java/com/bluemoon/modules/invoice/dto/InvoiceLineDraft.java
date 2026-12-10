package com.bluemoon.modules.invoice.dto;

import java.math.BigDecimal;

/** In-memory invoice line snapshot. It is deliberately not a JPA entity. */
public record InvoiceLineDraft(Long feeTypeId, String feeNameSnapshot, String unitSnapshot,
                               BigDecimal areaSnapshot, BigDecimal unitPriceSnapshot, BigDecimal amount,
                               com.bluemoon.modules.fee.entity.CalculationMethod calculationMethodSnapshot, BigDecimal quantitySnapshot,
                               java.util.List<VehicleChargeSnapshot> vehiclesSnapshot) {
    public InvoiceLineDraft { vehiclesSnapshot=java.util.List.copyOf(vehiclesSnapshot); }
    public InvoiceLineDraft(Long id,String name,String unit,BigDecimal area,BigDecimal price,BigDecimal amount,
            com.bluemoon.modules.fee.entity.CalculationMethod method,BigDecimal quantity) {
        this(id,name,unit,area,price,amount,method,quantity,java.util.List.of());
    }
    public InvoiceLineDraft(Long feeTypeId,String name,String unit,BigDecimal area,BigDecimal price,BigDecimal amount) {
        this(feeTypeId,name,unit,area,price,amount,com.bluemoon.modules.fee.entity.CalculationMethod.BY_AREA,area);
    }
}
