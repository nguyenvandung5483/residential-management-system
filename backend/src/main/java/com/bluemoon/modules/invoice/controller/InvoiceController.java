package com.bluemoon.modules.invoice.controller;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.invoice.dto.InvoiceResponse;
import com.bluemoon.modules.invoice.service.InvoiceQueryService;
import com.bluemoon.security.SessionUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {
    private final InvoiceQueryService queries;
    public InvoiceController(InvoiceQueryService queries){this.queries=queries;}
    @GetMapping
    public PageResponse<InvoiceResponse> list(@AuthenticationPrincipal SessionUser actor,
            @RequestParam(defaultValue="") String q,@RequestParam(required=false) Long feePeriodId,
            @RequestParam(required=false) Long apartmentId,@RequestParam(required=false) Long householdId,
            @RequestParam(defaultValue="") String status,@RequestParam(required=false) Boolean overdue,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,
            @RequestParam(defaultValue="issuedAt,desc") String sort) {
        return queries.list(actor,q,feePeriodId,apartmentId,householdId,status,overdue,page,size,sort);
    }
    @GetMapping("/{id}")
    public InvoiceResponse detail(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id){return queries.detail(actor,id);}
    @GetMapping("/{id}/items")
    public List<InvoiceResponse.Item> items(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id){return queries.detail(actor,id).items();}
}
