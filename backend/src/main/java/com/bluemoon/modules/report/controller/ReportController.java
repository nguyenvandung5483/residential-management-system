package com.bluemoon.modules.report.controller;

import com.bluemoon.modules.report.dto.DashboardResponse;
import com.bluemoon.modules.report.dto.DonationReportResponse;
import com.bluemoon.modules.report.dto.ResidencyReportResponse;
import com.bluemoon.modules.report.service.ReportService;
import com.bluemoon.security.SessionUser;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReportController {
    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping("/api/reports/donations")
    public DonationReportResponse donations(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String status) {
        return service.donations(actor, fromDate, toDate, status);
    }

    @GetMapping("/api/reports/residency")
    public ResidencyReportResponse residency(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return service.residency(actor, asOfDate, fromDate, toDate);
    }

    @GetMapping("/api/dashboard")
    public DashboardResponse dashboard(@AuthenticationPrincipal SessionUser actor) {
        return service.dashboard(actor);
    }
}
