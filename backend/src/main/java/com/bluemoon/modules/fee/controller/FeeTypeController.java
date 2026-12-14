package com.bluemoon.modules.fee.controller;

import com.bluemoon.common.dto.*;
import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.service.FeeTypeService;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/fee-types")
public class FeeTypeController {
    private final FeeTypeService fees;
    public FeeTypeController(FeeTypeService fees) { this.fees = fees; }

    @GetMapping
    public PageResponse<FeeTypeResponse> list(@AuthenticationPrincipal SessionUser actor,
            @RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String code,
            @RequestParam(defaultValue = "") String active, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @RequestParam(defaultValue = "code,asc") String sort) {
        return fees.list(actor, q, code, active, page, size, sort);
    }
    @GetMapping("/{id}")
    public FeeTypeResponse detail(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id) { return fees.detail(actor, id); }
    @PostMapping
    public ResponseEntity<FeeTypeResponse> create(@AuthenticationPrincipal SessionUser actor, @Valid @RequestBody CreateFeeTypeRequest body) {
        var result = fees.create(actor, body);
        return ResponseEntity.created(URI.create("/api/fee-types/" + result.id())).body(result);
    }
    @PutMapping("/{id}")
    public FeeTypeResponse update(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @Valid @RequestBody UpdateFeeTypeRequest body) {
        return fees.update(actor, id, body);
    }
    @PatchMapping("/{id}/status")
    public FeeTypeResponse status(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @Valid @RequestBody ChangeFeeTypeStatusRequest body) {
        return fees.changeStatus(actor, id, body.active());
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> constraint(DataIntegrityViolationException error) {
        String cause = String.valueOf(error.getMostSpecificCause().getMessage());
        for (String field : new String[]{"code", "name"}) {
            if (cause.contains("uk_fee_types_" + field)) {
                var failure = FeeTypeService.duplicate(field);
                return ResponseEntity.status(failure.status()).body(new ApiErrorResponse(failure.code(), failure.getMessage(), failure.fields(), Map.of(), Instant.now()));
            }
        }
        return ResponseEntity.status(409).body(ApiErrorResponse.of("DATA_CONFLICT", "Dữ liệu khoản phí không thỏa điều kiện lưu"));
    }
}
