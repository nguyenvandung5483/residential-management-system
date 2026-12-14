package com.bluemoon.modules.billing.controller;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.billing.dto.*;
import com.bluemoon.modules.billing.entity.InvoiceStatus;
import com.bluemoon.modules.billing.service.BillingService;
import com.bluemoon.modules.billing.service.SePayPollingService;
import com.bluemoon.modules.billing.service.ArticleDonationService;
import com.bluemoon.security.SessionUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api")
public class BillingController {
    private final BillingService billingService;
    private final ArticleDonationService articleDonations;

    public BillingController(BillingService billingService, ArticleDonationService articleDonations) {
        this.billingService = billingService;
        this.articleDonations = articleDonations;
    }

    @GetMapping("/donations")
    public List<SePayPollingService.DonationTransactionDto> listDonations() {
        return articleDonations.list();
    }

    @PostMapping("/fee-periods/{periodId}/issue-invoices")
    public IssueInvoicesResponse issueInvoices(@PathVariable Long periodId, @AuthenticationPrincipal SessionUser user) {
        return billingService.issueInvoicesForPeriod(periodId, user);
    }

    @GetMapping("/billing/invoices")
    public PageResponse<InvoiceResponse> listInvoices(
            @RequestParam(required = false) Long periodId,
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @AuthenticationPrincipal SessionUser user) {
        return billingService.listInvoices(periodId, status, q, page, size, user);
    }

    @GetMapping("/billing/invoices/my")
    public List<InvoiceResponse> listMyInvoices(@AuthenticationPrincipal SessionUser user) {
        return billingService.listMyInvoices(user);
    }

    @GetMapping("/billing/invoices/{id}")
    public InvoiceResponse getInvoice(@PathVariable Long id, @AuthenticationPrincipal SessionUser user) {
        return billingService.getInvoice(id, user);
    }

    @GetMapping("/billing/invoices/{id}/qr")
    public PaymentQrResponse getPaymentQr(@PathVariable Long id, @AuthenticationPrincipal SessionUser user) {
        return billingService.getPaymentQr(id, user);
    }

    @PostMapping("/billing/invoices/{id}/confirm-payment")
    public InvoiceResponse confirmPayment(@PathVariable Long id, @RequestBody(required = false) ConfirmPaymentRequest request, @AuthenticationPrincipal SessionUser user) {
        return billingService.confirmPaymentManual(id, request, user);
    }

    @PostMapping("/billing/invoices/{id}/remind")
    public java.util.Map<String, Boolean> sendReminder(@PathVariable Long id, @AuthenticationPrincipal SessionUser user) {
        billingService.sendReminder(id, user);
        return java.util.Map.of("ok", true);
    }

    @GetMapping("/notifications")
    public List<NotificationLogResponse> listNotifications() {
        return billingService.listRecentNotifications();
    }

    @PostMapping("/payments/webhook")
    public InvoiceResponse handleWebhook(
            @RequestHeader(value = "X-Webhook-Secret", required = false) String secret,
            @RequestBody PaymentWebhookRequest request) {
        return billingService.handleBankWebhook(secret, request);
    }
}
