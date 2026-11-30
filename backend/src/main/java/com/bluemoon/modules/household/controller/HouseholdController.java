package com.bluemoon.modules.household.controller;

import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.household.dto.*;
import com.bluemoon.modules.household.service.HouseholdService;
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
@RequestMapping("/api/households")
public class HouseholdController {
    private final HouseholdService households;

    public HouseholdController(HouseholdService households) {
        this.households = households;
    }

    @GetMapping
    public PageResponse<HouseholdResponse> list(@AuthenticationPrincipal SessionUser actor,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "code,asc") String sort) {
        return households.list(actor, q, status, apartmentId, page, size, sort);
    }

    @GetMapping("/apartment-candidates")
    public PageResponse<ApartmentCandidateResponse> apartmentCandidates(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page) {
        return households.apartmentCandidates(q, page);
    }

    @GetMapping("/{id}")
    public HouseholdDetailResponse detail(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id) {
        return households.detail(actor, id);
    }

    @PostMapping
    public ResponseEntity<HouseholdDetailResponse> create(@AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody CreateHouseholdRequest body) {
        var result = households.create(actor, body);
        return ResponseEntity.created(URI.create("/api/households/" + result.id())).body(result);
    }

    @PutMapping("/{id}")
    public HouseholdDetailResponse update(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id,
            @Valid @RequestBody UpdateHouseholdRequest body) {
        return households.update(actor, id, body);
    }

    @PutMapping("/{id}/representative")
    public HouseholdDetailResponse changeRepresentative(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id,
            @Valid @RequestBody ChangeRepresentativeRequest body) {
        return households.changeRepresentative(actor, id, body);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> constraint(DataIntegrityViolationException error) {
        String message = String.valueOf(error.getMostSpecificCause().getMessage());
        if (message.contains("uk_households_apartment")) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "HOUSEHOLD_APARTMENT_OCCUPIED", "Căn hộ đã có hộ gia đình hiện tại",
                    Map.of("apartmentId", "Căn hộ đã có hộ gia đình hiện tại"), Map.of(), Instant.now()));
        }
        if (message.contains("uk_households_code")) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "HOUSEHOLD_CODE_TAKEN", "Mã hộ gia đình đã được sử dụng",
                    Map.of("code", "Mã hộ gia đình đã được sử dụng"), Map.of(), Instant.now()));
        }
        if (message.contains("uk_residents_national_id")) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "RESIDENT_NATIONAL_ID_TAKEN", "Số CCCD/định danh đã được sử dụng",
                    Map.of("representative.nationalId", "Số CCCD/định danh đã được sử dụng"), Map.of(), Instant.now()));
        }
        return ResponseEntity.status(409).body(ApiErrorResponse.of("DATA_CONFLICT", "Dữ liệu không thỏa điều kiện lưu"));
    }
}
