package com.bluemoon.modules.vehicle.controller;

import com.bluemoon.common.dto.*;
import com.bluemoon.modules.vehicle.dto.*;
import com.bluemoon.modules.vehicle.service.VehicleService;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {
    private final VehicleService service;
    public VehicleController(VehicleService service) { this.service = service; }
    public record StopRequest(@NotNull LocalDate endDate) {}
    @GetMapping("/statistics")
    public VehicleStatisticsResponse statistics(@AuthenticationPrincipal SessionUser actor) {
        return service.statistics(actor);
    }
    @GetMapping public PageResponse<VehicleResponse> list(@AuthenticationPrincipal SessionUser actor,
        @RequestParam(defaultValue="") String q, @RequestParam(defaultValue="") String type,
        @RequestParam(defaultValue="") String status, @RequestParam(required=false) Long householdId,
        @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.list(actor, q, type, status, householdId, page, size);
    }
    @GetMapping("/{id}") public VehicleResponse detail(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id) { return service.detail(actor, id); }
    @GetMapping("/{id}/history") public List<ParkingHistoryResponse> history(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id) { return service.history(actor, id); }
    @PostMapping public ResponseEntity<VehicleResponse> create(@AuthenticationPrincipal SessionUser actor, @Valid @RequestBody VehicleRequest body) {
        var result = service.create(actor, body);
        return ResponseEntity.created(java.net.URI.create("/api/vehicles/" + result.id())).body(result);
    }
    @PutMapping("/{id}") public VehicleResponse update(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @Valid @RequestBody VehicleRequest body) { return service.update(actor, id, body); }
    @PostMapping("/{id}/stop") public VehicleResponse stop(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @Valid @RequestBody StopRequest body) { return service.stop(actor, id, body.endDate()); }
    @PostMapping("/{id}/registrations") public VehicleResponse register(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @Valid @RequestBody VehicleRequest body) { return service.registerAgain(actor, id, body); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> conflict(DataIntegrityViolationException e) {
        if (String.valueOf(e.getMostSpecificCause().getMessage()).contains("uq_parking_active_plate"))
            return ResponseEntity.status(409).body(ApiErrorResponse.of("VEHICLE_PLATE_ACTIVE", "Biển số đang được đăng ký gửi xe"));
        return ResponseEntity.status(409).body(ApiErrorResponse.of("VEHICLE_CONFLICT", "Dữ liệu phương tiện đã thay đổi hoặc không hợp lệ. Vui lòng tải lại"));
    }
}
