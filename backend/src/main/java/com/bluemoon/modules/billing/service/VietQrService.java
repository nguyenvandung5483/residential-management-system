package com.bluemoon.modules.billing.service;

import com.bluemoon.modules.billing.dto.PaymentQrResponse;
import com.bluemoon.modules.billing.entity.Invoice;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Service
public class VietQrService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.bluemoon.config.IntegrationSettings settings;

    private String config(String name, String fallback) {
        return settings == null ? fallback : settings.value(name);
    }

    @Value("${bluemoon.payment.vietqr.bank-id:MB}")
    private String bankId;

    @Value("${bluemoon.payment.vietqr.account-no:0123456789}")
    private String accountNo;

    @Value("${bluemoon.payment.vietqr.account-name:BAN QUAN LY BLUEMOON}")
    private String accountName;

    @Value("${bluemoon.payment.vietqr.template:compact2}")
    private String template;

    public PaymentQrResponse buildQrResponse(Invoice invoice) {
        String bankId = config("bankId", this.bankId);
        String accountNo = config("accountNo", this.accountNo);
        String accountName = config("accountName", this.accountName);
        String template = config("template", this.template);
        BigDecimal remaining = invoice.getTotalAmount().subtract(invoice.getPaidAmount());
        if (remaining.compareTo(BigDecimal.ZERO) < 0) {
            remaining = BigDecimal.ZERO;
        }
        long amountVnd = remaining.setScale(0, RoundingMode.HALF_UP).longValue();
        String qrUrl = buildQrImageUrl(amountVnd, invoice.getPaymentCode());
        return new PaymentQrResponse(
                invoice.getId(),
                invoice.getPaymentCode(),
                remaining,
                invoice.getStatus(),
                bankId,
                accountNo,
                accountName,
                qrUrl
        );
    }

    public String buildQrImageUrl(long amountVnd, String paymentCode) {
        String bankId = config("bankId", this.bankId);
        String accountNo = config("accountNo", this.accountNo);
        String accountName = config("accountName", this.accountName);
        String template = config("template", this.template);
        String encodedInfo = URLEncoder.encode(paymentCode, StandardCharsets.UTF_8);
        String encodedName = URLEncoder.encode(accountName, StandardCharsets.UTF_8);
        return String.format(
                "https://img.vietqr.io/image/%s-%s-%s.png?amount=%d&addInfo=%s&accountName=%s",
                bankId, accountNo, template, amountVnd, encodedInfo, encodedName
        );
    }

    public PaymentQrResponse buildQrResponse(com.bluemoon.modules.billing.dto.InvoiceResponse invoice) {
        String bankId = config("bankId", this.bankId);
        String accountNo = config("accountNo", this.accountNo);
        String accountName = config("accountName", this.accountName);
        String template = config("template", this.template);
        BigDecimal remaining = invoice.totalAmount().subtract(invoice.paidAmount()).max(BigDecimal.ZERO);
        return new PaymentQrResponse(invoice.id(), invoice.paymentCode(), remaining, invoice.status(),
                bankId, accountNo, accountName, buildQrImageUrl(remaining.longValueExact(), invoice.paymentCode()));
    }
}
