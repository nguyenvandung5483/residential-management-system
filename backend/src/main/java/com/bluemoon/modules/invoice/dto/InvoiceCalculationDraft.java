package com.bluemoon.modules.invoice.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Complete calculation/snapshot result before an eventual issuance transaction. */
public record InvoiceCalculationDraft(Long feePeriodId, Long apartmentId, Long householdId, Long responsibleUserId,
                                      Long representativeResidentId, String apartmentCodeSnapshot,
                                      BigDecimal apartmentAreaSnapshot, String payerNameSnapshot,
                                      Instant cutoff, List<InvoiceLineDraft> items, BigDecimal totalAmount) {
    public InvoiceCalculationDraft {
        items = List.copyOf(items);
    }
}
