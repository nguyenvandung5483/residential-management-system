package com.bluemoon.modules.invoice.service;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Immutable snapshot: the async mail worker never accesses lazy JPA entities. */
public record InvoicePaymentEmail(String recipientEmail, String recipientName, String apartmentCode,
        String periodName, String invoiceNo, BigDecimal amount, LocalDate dueDate) {}
