package com.bluemoon.modules.receipt.controller;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.receipt.dto.ReceiptResponse;
import com.bluemoon.modules.receipt.service.ReceiptService;
import com.bluemoon.security.SessionUser;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only query endpoints for immutable receipts; issuance happens atomically via ReceiptService. */
@RestController
@RequestMapping("/api/receipts")
public class ReceiptController {
    private final ReceiptService receipts;

    public ReceiptController(ReceiptService receipts) {
        this.receipts = receipts;
    }

    @GetMapping
    public PageResponse<ReceiptResponse> list(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "") String receiptType,
            @RequestParam(defaultValue = "") String paymentMethod,
            @RequestParam(required = false) Long householdId,
            @RequestParam(required = false) Long donationCampaignId,
            @RequestParam(required = false) Long invoiceId,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "paidAt,desc") String sort) {
        return receipts.list(
                actor,
                fromDate,
                toDate,
                receiptType,
                paymentMethod,
                householdId,
                donationCampaignId,
                invoiceId,
                q,
                page,
                size,
                sort);
    }

    @GetMapping("/me")
    public PageResponse<ReceiptResponse> mine(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "") String receiptType,
            @RequestParam(defaultValue = "") String paymentMethod,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "paidAt,desc") String sort) {
        return receipts.list(
                actor,
                fromDate,
                toDate,
                receiptType,
                paymentMethod,
                null,
                null,
                null,
                q,
                page,
                size,
                sort);
    }

    @GetMapping("/{id}")
    public ReceiptResponse detail(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long id) {
        return receipts.detail(actor, id);
    }
}
