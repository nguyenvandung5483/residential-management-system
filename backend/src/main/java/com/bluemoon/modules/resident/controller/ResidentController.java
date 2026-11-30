package com.bluemoon.modules.resident.controller;

import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.resident.dto.CreateResidentRequest;
import com.bluemoon.modules.resident.dto.ResidentResponse;
import com.bluemoon.modules.resident.dto.UpdateResidentRequest;
import com.bluemoon.modules.resident.service.ResidentService;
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
@RequestMapping("/api/residents")
public class ResidentController {
    private final ResidentService residents;

    public ResidentController(ResidentService residents) {
        this.residents = residents;
    }

    @GetMapping
    public PageResponse<ResidentResponse> list(@AuthenticationPrincipal SessionUser actor,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) Long householdId,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "fullName,asc") String sort) {
        return residents.list(actor, q, apartmentId, householdId, status, page, size, sort);
    }

    @GetMapping("/{id}")
    public ResidentResponse detail(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id) {
        return residents.detail(actor, id);
    }

    @PostMapping
    public ResponseEntity<ResidentResponse> create(@AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody CreateResidentRequest body) {
        var result = residents.create(actor, body);
        return ResponseEntity.created(URI.create("/api/residents/" + result.id())).body(result);
    }

    @PutMapping("/{id}")
    public ResidentResponse update(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id,
            @Valid @RequestBody UpdateResidentRequest body) {
        return residents.update(actor, id, body);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> constraint(DataIntegrityViolationException error) {
        String message = String.valueOf(error.getMostSpecificCause().getMessage());
        if (message.contains("uk_residents_national_id")) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "RESIDENT_NATIONAL_ID_TAKEN", "Số CCCD/định danh đã được sử dụng",
                    Map.of("nationalId", "Số CCCD/định danh đã được sử dụng"), Map.of(), Instant.now()));
        }
        return ResponseEntity.status(409).body(ApiErrorResponse.of("DATA_CONFLICT", "Dữ liệu không thỏa điều kiện lưu"));
    }
}
