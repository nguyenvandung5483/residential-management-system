package com.bluemoon.modules.receipt.controller;

import com.bluemoon.modules.receipt.dto.*;
import com.bluemoon.modules.receipt.service.CashPaymentService;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/invoices")
public class CashPaymentController {
    private final CashPaymentService service;
    public CashPaymentController(CashPaymentService service){this.service=service;}
    @PostMapping("/{id}/cash-payment")
    public CashPaymentResponse collect(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id,
            @Valid @RequestBody CashPaymentRequest request){return service.collect(actor,id,request);}
}
