package com.bluemoon.modules.receipt.dto;
import java.math.BigDecimal;
import java.time.Instant;
public record ReconciliationItem(String id,String transactionId,String invoiceId,String channel,String providerReference,String sourceTransactionId,String eventId,BigDecimal expectedAmount,BigDecimal amount,String currency,String providerStatus,String disposition,boolean signatureValid,Instant receivedAt) {}
