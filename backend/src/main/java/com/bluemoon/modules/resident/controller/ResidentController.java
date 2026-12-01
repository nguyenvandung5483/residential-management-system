package com.bluemoon.modules.resident.controller;

import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.household.dto.ResidenceEventResponse;
import com.bluemoon.modules.resident.dto.CreateResidentRequest;
import com.bluemoon.modules.resident.dto.MoveOutResidentRequest;
import com.bluemoon.modules.resident.dto.ResidentResponse;
import com.bluemoon.modules.resident.dto.UpdateResidentRequest;
import com.bluemoon.modules.resident.service.ResidentService;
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
@RequestMapping("/api/residents")
public class ResidentController {
    private final ResidentService residents;

    public ResidentController(ResidentService residents) {
        this.residents = residents;
    }

    @GetMapping
    public PageResponse<ResidentResponse> list(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) Long householdId,
            @RequestParam(defaultValue = "") String active,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "fullName,asc") String sort) {
        String effectiveActive = active.isBlank() ? status : active;
        return residents.search(q, effectiveActive, householdId, apartmentId, page, size, sort);
    }

    @GetMapping("/{id}")
    public ResidentResponse detail(@PathVariable Long id) {
        return residents.get(id);
    }

    @GetMapping("/{id}/events")
    public List<ResidenceEventResponse> events(@PathVariable Long id) {
        return residents.events(id);
    }

    @PostMapping
    public ResponseEntity<ResidentResponse> create(
            @AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody CreateResidentRequest body) {
        var result = residents.create(actor, body);
        return ResponseEntity.created(URI.create("/api/residents/" + result.id())).body(result);
    }

    @PutMapping("/{id}")
    public ResidentResponse update(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long id,
            @Valid @RequestBody UpdateResidentRequest body) {
        return residents.update(actor, id, body);
    }

    @PostMapping("/{id}/move-out")
    public ResidentResponse moveOut(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long id,
            @Valid @RequestBody MoveOutResidentRequest body) {
        return residents.moveOut(actor, id, body);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> constraint(DataIntegrityViolationException error) {
        String message = String.valueOf(error.getMostSpecificCause().getMessage());
        if (message.contains("uk_residents_active_identity_number")) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "RESIDENT_IDENTITY_NUMBER_TAKEN",
                    "Số CCCD/định danh đã được sử dụng bởi nhân khẩu đang cư trú",
                    Map.of("identityNumber", "Số CCCD/định danh đã tồn tại trong danh sách đang cư trú"),
                    Map.of(),
                    Instant.now()));
        }
        if (message.contains("uk_residents_active_head")) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "MULTIPLE_HEAD_NOT_ALLOWED",
                    "Mỗi hộ đang cư trú chỉ được có một chủ hộ",
                    Map.of("relationship", "Không thể gán vai trò Chủ hộ trực tiếp tại đây"),
                    Map.of(),
                    Instant.now()));
        }
        return ResponseEntity.status(409).body(ApiErrorResponse.of("DATA_CONFLICT", "Dữ liệu không thỏa điều kiện lưu"));
    }
}
