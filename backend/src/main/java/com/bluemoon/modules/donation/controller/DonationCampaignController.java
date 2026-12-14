package com.bluemoon.modules.donation.controller;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.donation.dto.CampaignRequest;
import com.bluemoon.modules.donation.dto.CampaignResponse;
import com.bluemoon.modules.donation.dto.DonationQrConfirmRequest;
import com.bluemoon.modules.donation.dto.DonationQrResponse;
import com.bluemoon.modules.donation.dto.DonationRequest;
import com.bluemoon.modules.donation.dto.DonationStatistics;
import com.bluemoon.modules.donation.service.DonationCampaignService;
import com.bluemoon.modules.receipt.dto.ReceiptResponse;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/donation-campaigns")
public class DonationCampaignController {
    @PostMapping("/{id}/notify") public java.util.Map<String,Integer> notifyResidents(@AuthenticationPrincipal SessionUser a,@PathVariable long id){return java.util.Map.of("emailsQueued",service.notifyResidents(a,id));}
    private final DonationCampaignService service;

    public DonationCampaignController(DonationCampaignService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<CampaignResponse> list(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(actor, status, q, page, size);
    }

    @PostMapping
    public CampaignResponse create(
            @AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody CampaignRequest request) {
        return service.create(actor, request);
    }

    @PutMapping("/{id}")
    public CampaignResponse update(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable long id,
            @Valid @RequestBody CampaignRequest request) {
        return service.update(actor, id, request);
    }

    @PostMapping("/{id}/close")
    public CampaignResponse close(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable long id) {
        return service.close(actor, id);
    }

    @PostMapping("/{id}/donations")
    public ReceiptResponse donate(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable long id,
            @Valid @RequestBody DonationRequest request) {
        return service.donate(actor, id, request);
    }

    @GetMapping("/{id}/qr")
    public DonationQrResponse qrInfo(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable long id,
            @RequestParam(required = false) Long householdId,
            @RequestParam long amount) {
        return service.qrInfo(actor, id, householdId, amount);
    }

    @PostMapping("/{id}/qr-mock-settle")
    public ReceiptResponse mockQrSettle(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable long id,
            @Valid @RequestBody DonationQrConfirmRequest request) {
        return service.mockQrSettle(actor, id, request);
    }

    @GetMapping("/{id}/donations")
    public PageResponse<ReceiptResponse> donations(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable long id,
            @RequestParam(required = false) Long householdId,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.donations(actor, id, householdId, q, page, size);
    }

    @GetMapping("/{id}/statistics")
    public DonationStatistics statistics(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable long id) {
        return service.statistics(actor, id);
    }
}
