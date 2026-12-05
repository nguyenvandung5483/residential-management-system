package com.bluemoon.modules.receipt.controller;
import com.bluemoon.modules.receipt.dto.*;
import com.bluemoon.modules.receipt.service.QrPaymentService;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
@RestController public class QrPaymentController {
 private final QrPaymentService service;public QrPaymentController(QrPaymentService s){service=s;}
 @PostMapping("/api/invoices/{id}/qr-payment") public QrPaymentResponse open(@AuthenticationPrincipal SessionUser actor,@PathVariable long id,@Valid @RequestBody CreateQrPaymentRequest r){return service.open(actor,id,r);}
 @GetMapping("/api/payment-transactions/{id}") public QrPaymentResponse status(@AuthenticationPrincipal SessionUser actor,@PathVariable long id){return service.status(actor,id);}
 @PostMapping("/api/payment-transactions/{id}/simulate-success") public QrPaymentResponse simulate(@AuthenticationPrincipal SessionUser actor,@PathVariable long id){return service.simulate(actor,id);}
 @PostMapping("/api/payments/qr/callback") public Map<String,Object> callback(@Valid @RequestBody QrCallbackRequest p,@RequestHeader(value="X-Payment-Signature",required=false) String signature){return service.callback(p,signature);}
 @GetMapping("/api/payment-reconciliation") public com.bluemoon.common.dto.PageResponse<ReconciliationItem> exceptions(@AuthenticationPrincipal SessionUser actor,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.exceptions(actor,page,size);}
}
