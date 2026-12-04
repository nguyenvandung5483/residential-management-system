package com.bluemoon.modules.receipt.dto;
import java.time.Instant;
public record PaymentTransactionStatus(String transactionId,String invoiceId,String status,String expectedAmount,String receivedAmount,String currency,Instant expiresAt,String receiptCode) {}
