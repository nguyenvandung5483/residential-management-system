package com.bluemoon.modules.household.controller;

import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.household.dto.ApartmentCandidateResponse;
import com.bluemoon.modules.household.dto.ChangeRepresentativeRequest;
import com.bluemoon.modules.household.dto.CreateHouseholdRequest;
import com.bluemoon.modules.household.dto.HouseholdDetailResponse;
import com.bluemoon.modules.household.dto.HouseholdResponse;
import com.bluemoon.modules.household.dto.MoveOutHouseholdRequest;
import com.bluemoon.modules.household.dto.ResidenceEventResponse;
import com.bluemoon.modules.household.dto.UpdateHouseholdRequest;
import com.bluemoon.modules.household.service.HouseholdContactService;
import com.bluemoon.modules.household.service.HouseholdService;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/households")
public class HouseholdController {
    private final HouseholdService households;
    private final HouseholdContactService contacts;

    public HouseholdController(HouseholdService households, HouseholdContactService contacts) {
        this.households = households;
        this.contacts = contacts;
    }

    @GetMapping
    public PageResponse<HouseholdResponse> list(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "") String active,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "moveInDate,desc") String sort) {
        String effectiveStatus = active.isBlank() ? status : active;
        return households.list(actor, q, effectiveStatus, apartmentId, page, size, sort);
    }

    @GetMapping("/me")
    public HouseholdDetailResponse own(@AuthenticationPrincipal SessionUser actor) {
        return contacts.readOwnHousehold(actor);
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

    @GetMapping("/{id}/events")
    public List<ResidenceEventResponse> events(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id) {
        return households.events(actor, id);
    }

    @PostMapping
    public ResponseEntity<HouseholdDetailResponse> create(
            @AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody CreateHouseholdRequest body) {
        var result = households.create(actor, body);
        return ResponseEntity.created(URI.create("/api/households/" + result.id())).body(result);
    }

    @PutMapping("/{id}")
    public HouseholdDetailResponse update(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long id,
            @Valid @RequestBody UpdateHouseholdRequest body) {
        return households.update(actor, id, body);
    }

    @PutMapping("/{id}/representative")
    public HouseholdDetailResponse changeRepresentative(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long id,
            @Valid @RequestBody ChangeRepresentativeRequest body) {
        return households.changeRepresentative(actor, id, body);
    }

    @PostMapping("/{id}/move-out")
    public HouseholdDetailResponse moveOut(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long id,
            @Valid @RequestBody MoveOutHouseholdRequest body) {
        return households.moveOut(actor, id, body);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> constraint(DataIntegrityViolationException error) {
        return mapConstraintViolation(error);
    }

    static ResponseEntity<ApiErrorResponse> mapConstraintViolation(DataIntegrityViolationException error) {
        String message = String.valueOf(error.getMostSpecificCause().getMessage());
        if (message.contains("uk_households_current_apartment")) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "HOUSEHOLD_APARTMENT_OCCUPIED", "Căn hộ đã có hộ gia đình đang cư trú",
                    Map.of("apartmentId", "Căn hộ đã có hộ gia đình đang cư trú"), Map.of(), Instant.now()));
        }
        if ((message.contains("uk_residents_active_identity_number") || message.contains("uk_residents_identity_number"))) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "RESIDENT_IDENTITY_NUMBER_TAKEN", "Số CCCD/định danh đã được sử dụng bởi nhân khẩu đang cư trú",
                    Map.of("representative.identityNumber", "Số CCCD/định danh đã tồn tại trong danh sách đang cư trú"),
                    Map.of(), Instant.now()));
        }
        if (message.contains("uk_residents_active_head")) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "MULTIPLE_HEAD_NOT_ALLOWED", "Mỗi hộ đang cư trú chỉ được có một chủ hộ",
                    Map.of(), Map.of(), Instant.now()));
        }
        if (message.contains("uk_users_username")) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "USERNAME_TAKEN", "Tên đăng nhập đã được sử dụng",
                    Map.of("account.username", "Tên đăng nhập đã được sử dụng"), Map.of(), Instant.now()));
        }
        return ResponseEntity.status(409).body(ApiErrorResponse.of("DATA_CONFLICT", "Dữ liệu không thỏa điều kiện lưu"));
    }
}
