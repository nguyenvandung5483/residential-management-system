package com.bluemoon.modules.invoice.dto;

import java.math.BigDecimal;

/** In-memory invoice line snapshot. It is deliberately not a JPA entity. */
public record InvoiceLineDraft(Long feeTypeId, String feeNameSnapshot, String unitSnapshot,
                               BigDecimal areaSnapshot, BigDecimal unitPriceSnapshot, BigDecimal amount,
                               com.bluemoon.modules.fee.entity.CalculationMethod calculationMethodSnapshot, BigDecimal quantitySnapshot) {
    public InvoiceLineDraft(Long feeTypeId,String name,String unit,BigDecimal area,BigDecimal price,BigDecimal amount) {
        this(feeTypeId,name,unit,area,price,amount,com.bluemoon.modules.fee.entity.CalculationMethod.BY_AREA,area);
    }
}
