package com.bluemoon.modules.receipt.dto;
import java.time.Instant;
public record QrPaymentResponse(String transactionId,String invoiceId,String providerReference,String amount,String currency,String status,String qrPayload,Instant expiresAt) {}
