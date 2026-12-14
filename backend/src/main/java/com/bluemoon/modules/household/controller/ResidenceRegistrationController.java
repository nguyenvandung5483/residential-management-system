package com.bluemoon.modules.household.controller;

import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.household.dto.CreateRegistrationRequest;
import com.bluemoon.modules.household.dto.EndRegistrationRequest;
import com.bluemoon.modules.household.dto.ResidenceRegistrationResponse;
import com.bluemoon.modules.household.service.ResidenceRegistrationService;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/residence-registrations")
public class ResidenceRegistrationController {
    private final ResidenceRegistrationService registrations;

    public ResidenceRegistrationController(ResidenceRegistrationService registrations) {
        this.registrations = registrations;
    }

    @GetMapping
    public PageResponse<ResidenceRegistrationResponse> list(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Long householdId,
            @RequestParam(required = false) Long residentId,
            @RequestParam(defaultValue = "") String type,
            @RequestParam(defaultValue = "") String registrationType,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "") String effectiveState,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {
        String effectiveType = registrationType.isBlank() ? type : registrationType;
        return registrations.search(
                actor, q, householdId, residentId, effectiveType, status, effectiveState, asOfDate, page, size, sort);
    }

    @GetMapping("/{id}")
    public ResidenceRegistrationResponse detail(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate) {
        return registrations.detail(actor, id, asOfDate);
    }

    @PostMapping
    public ResponseEntity<ResidenceRegistrationResponse> create(
            @AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody CreateRegistrationRequest body) {
        var created = registrations.create(actor, body);
        return ResponseEntity.created(URI.create("/api/residence-registrations/" + created.id())).body(created);
    }

    @PostMapping("/{id}/end")
    public ResidenceRegistrationResponse end(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long id,
            @Valid @RequestBody EndRegistrationRequest body) {
        return registrations.end(actor, id, body);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> constraint(DataIntegrityViolationException error) {
        String message = String.valueOf(error.getMostSpecificCause().getMessage());
        if (message.contains("uk_residents_identity_number") || message.contains("uk_residents_active_identity_number")) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "RESIDENT_IDENTITY_NUMBER_TAKEN",
                    "Số CCCD/định danh đã tồn tại trong hệ thống",
                    Map.of("newResident.identityNumber", "Số định danh 12 chữ số đã được sử dụng"),
                    Map.of(),
                    Instant.now()));
        }
        return ResponseEntity.status(409).body(ApiErrorResponse.of("DATA_CONFLICT", "Dữ liệu đăng ký không thỏa điều kiện lưu"));
    }
}
