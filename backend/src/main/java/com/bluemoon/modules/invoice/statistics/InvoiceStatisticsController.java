package com.bluemoon.modules.invoice.statistics;

import com.bluemoon.security.SessionUser;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/invoice-statistics")
public class InvoiceStatisticsController {
    private final InvoiceStatisticsService service;
    public InvoiceStatisticsController(InvoiceStatisticsService service){this.service=service;}
    @GetMapping
    public InvoiceStatisticsResponse summary(@AuthenticationPrincipal SessionUser actor,@RequestParam(required=false) Long feePeriodId) {
        return service.summary(actor,feePeriodId);
    }

    @GetMapping("/cash-flow")
    public CashFlowReportResponse cashFlow(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return service.cashFlow(actor, fromDate, toDate);
    }
}
