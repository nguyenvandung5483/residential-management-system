package com.bluemoon.modules.household.controller;

import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.household.dto.ApartmentCandidateResponse;
import com.bluemoon.modules.household.dto.CreateHouseholdRequest;
import com.bluemoon.modules.household.dto.HouseholdDetailResponse;
import com.bluemoon.modules.household.service.HouseholdService;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/household-intake")
public class HouseholdIntakeController {
    private final HouseholdService households;

    public HouseholdIntakeController(HouseholdService households) {
        this.households = households;
    }

    @GetMapping("/apartment-candidates")
    public PageResponse<ApartmentCandidateResponse> candidates(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page) {
        return households.apartmentCandidates(q, page);
    }

    @PostMapping
    public ResponseEntity<HouseholdDetailResponse> create(
            @AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody CreateHouseholdRequest body) {
        var result = households.create(actor, body);
        return ResponseEntity.created(URI.create("/api/households/" + result.id())).body(result);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> constraint(DataIntegrityViolationException error) {
        return HouseholdController.mapConstraintViolation(error);
    }
}
