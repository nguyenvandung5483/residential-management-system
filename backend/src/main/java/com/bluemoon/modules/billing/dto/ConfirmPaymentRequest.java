package com.bluemoon.modules.billing.dto;

import com.bluemoon.modules.billing.entity.PaymentMethod;

public record ConfirmPaymentRequest(
        PaymentMethod method,
        String transactionRef
) {}
