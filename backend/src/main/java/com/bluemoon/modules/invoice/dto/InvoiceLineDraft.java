package com.bluemoon.modules.invoice.dto;

import java.math.BigDecimal;

/** In-memory invoice line snapshot. It is deliberately not a JPA entity. */
public record InvoiceLineDraft(Long feeTypeId, String feeNameSnapshot, String unitSnapshot,
                               BigDecimal areaSnapshot, BigDecimal unitPriceSnapshot, BigDecimal amount) {}
