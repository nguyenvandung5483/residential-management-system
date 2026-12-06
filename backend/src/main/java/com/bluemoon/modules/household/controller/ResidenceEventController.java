package com.bluemoon.modules.household.controller;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.household.dto.ResidenceEventResponse;
import com.bluemoon.modules.household.dto.ConfirmResidenceTimeRequest;
import com.bluemoon.modules.household.service.ResidenceEventService;
import com.bluemoon.modules.household.service.ResidenceEffectiveTimeService;
import com.bluemoon.modules.invoice.service.InvoiceResponsibilityService;
import com.bluemoon.modules.invoice.service.InvoiceResponsibilityService.CutoffCheck;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import java.time.LocalDate;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("/api/residence-events")
public class ResidenceEventController {
    private final ResidenceEventService events;
    private final AdminWriteGuard adminGuard;
    private final InvoiceResponsibilityService responsibility;
    private final ResidenceEffectiveTimeService effectiveTimes;

    public ResidenceEventController(ResidenceEventService events, AdminWriteGuard adminGuard,
            InvoiceResponsibilityService responsibility, ResidenceEffectiveTimeService effectiveTimes) {
        this.events = events;
        this.adminGuard = adminGuard;
        this.responsibility=responsibility;
        this.effectiveTimes=effectiveTimes;
    }

    @GetMapping("/billing-cutoff-check")
    public CutoffCheck check(
            @AuthenticationPrincipal SessionUser actor) {
        return responsibility.check(actor);
    }

    @PostMapping("/{id}/confirm-effective-time")
    public ResponseEntity<Void> confirm(@AuthenticationPrincipal SessionUser actor,
            @PathVariable Long id, @Valid @RequestBody ConfirmResidenceTimeRequest request) {
        effectiveTimes.confirm(actor,id,request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public PageResponse<ResidenceEventResponse> list(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String eventType,
            @RequestParam(required = false) Long householdId,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) Long residentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "effectiveDate,desc") String sort) {
        adminGuard.authorizeManagementRead(actor, "Chỉ quản trị viên hoặc nhân viên được xem lịch sử biến động cư trú");
        return events.search(q, eventType, householdId, apartmentId, residentId, fromDate, toDate, page, size, sort);
    }
}
