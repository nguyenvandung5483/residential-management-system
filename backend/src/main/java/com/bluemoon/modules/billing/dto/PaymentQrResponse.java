package com.bluemoon.modules.billing.dto;

import com.bluemoon.modules.billing.entity.InvoiceStatus;
import java.math.BigDecimal;

public record PaymentQrResponse(
        Long invoiceId,
        String paymentCode,
        BigDecimal amount,
        InvoiceStatus status,
        String bankId,
        String accountNo,
        String accountName,
        String qrImageUrl
) {}
