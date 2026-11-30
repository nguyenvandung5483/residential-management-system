package com.bluemoon.modules.apartment.controller;

import com.bluemoon.common.dto.*;
import com.bluemoon.modules.apartment.dto.*;
import com.bluemoon.modules.apartment.service.*;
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
@RequestMapping("/api/apartments")
public class ApartmentController {
    private final ApartmentService apartments;
    public ApartmentController(ApartmentService apartments) { this.apartments = apartments; }
    @GetMapping
    public PageResponse<ApartmentResponse> list(@AuthenticationPrincipal SessionUser actor, @RequestParam(defaultValue = "") String q, @RequestParam(required = false) Integer floor,
            @RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @RequestParam(defaultValue = "code,asc") String sort) {
        return apartments.list(actor, q, floor, status, page, size, sort);
    }
    @GetMapping("/{id}")
    public ApartmentDetailResponse detail(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id) { return apartments.detail(actor, id); }
    @PostMapping("/{id}/copy-representative-payer")
    public ApartmentDetailResponse copyRepresentativeToPayer(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id) {
        return apartments.copyRepresentativeToPayer(actor, id);
    }
    @GetMapping("/owner-candidates")
    public PageResponse<ApartmentResponse.OwnerResponse> candidates(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int page) {
        return apartments.ownerCandidates(q, page);
    }
    @PutMapping("/{id}/owner")
    public ApartmentResponse owner(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @Valid @RequestBody AssignOwnerRequest body) {
        return apartments.assignOwner(actor, id, body.userId());
    }
    @PostMapping
    public ResponseEntity<ApartmentResponse> create(@AuthenticationPrincipal SessionUser actor, @Valid @RequestBody ApartmentRequest body) {
        var result = apartments.create(actor, body);
        return ResponseEntity.created(URI.create("/api/apartments/" + result.id())).body(result);
    }
    @PutMapping("/{id}")
    public ApartmentResponse update(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @Valid @RequestBody ApartmentRequest body) {
        return apartments.update(actor, id, body);
    }
    @ExceptionHandler(ApartmentException.class)
    ResponseEntity<ApiErrorResponse> failure(ApartmentException error) {
        return ResponseEntity.status(error.status()).body(new ApiErrorResponse(error.code(), error.getMessage(), error.fields(), Map.of(), Instant.now()));
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> constraint(DataIntegrityViolationException error) {
        if (String.valueOf(error.getMostSpecificCause().getMessage()).contains("uk_apartments_code")) return failure(ApartmentException.duplicateCode());
        return ResponseEntity.status(409).body(ApiErrorResponse.of("DATA_CONFLICT", "Dữ liệu không thỏa điều kiện lưu"));
    }
}
