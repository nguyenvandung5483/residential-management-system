package com.bluemoon.modules.invoice.dto;

import java.time.Instant;

/** Immutable selection, not an invoice and not a transfer of debt. */
public record InvoiceResponsibility(Long apartmentId, Long householdId, Long responsibleUserId,
                                    Long representativeResidentId, Instant cutoff) {}
