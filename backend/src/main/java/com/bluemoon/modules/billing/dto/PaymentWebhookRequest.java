package com.bluemoon.modules.billing.dto;

import java.math.BigDecimal;

public record PaymentWebhookRequest(
        String transactionRef,
        String content,
        BigDecimal transferAmount
) {}
