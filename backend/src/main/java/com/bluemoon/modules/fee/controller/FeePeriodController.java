package com.bluemoon.modules.fee.controller;

import com.bluemoon.common.dto.*;
import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.service.FeePeriodService;
import com.bluemoon.modules.fee.service.FeePeriodCollectionService;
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
@RequestMapping("/api/fee-periods")
public class FeePeriodController {
    private final FeePeriodService periods;
    private final FeePeriodCollectionService collection;
    public FeePeriodController(FeePeriodService periods, FeePeriodCollectionService collection) { this.periods = periods; this.collection=collection; }
    @org.springframework.beans.factory.annotation.Autowired private com.bluemoon.modules.invoice.service.PeriodPayerChoiceService payerChoices;
    @GetMapping("/{id}/payer-check")
    public com.bluemoon.modules.invoice.service.InvoiceResponsibilityService.CutoffCheck payerCheck(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id) {
        return payerChoices.check(actor,id);
    }
    @PostMapping("/{id}/start")
    public StartFeePeriodResponse start(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id,
            @Valid @RequestBody(required=false) StartFeePeriodRequest body) {
        return collection.start(actor,id,body==null?null:body.payerChoices());
    }
    @PostMapping("/{id}/pause")
    public FeePeriodResponse pause(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id,
            @RequestBody(required=false) EmptyFeePeriodActionRequest body) {
        return periods.changeCollectionPause(actor, id, true);
    }
    @PostMapping("/{id}/resume")
    public FeePeriodResponse resume(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id,
            @RequestBody(required=false) EmptyFeePeriodActionRequest body) {
        return periods.changeCollectionPause(actor, id, false);
    }
    @PostMapping
    public ResponseEntity<FeePeriodResponse> create(@AuthenticationPrincipal SessionUser actor, @Valid @RequestBody CreateFeePeriodRequest body) {
        var result = periods.create(actor, body);
        return ResponseEntity.created(URI.create("/api/fee-periods/" + result.id())).body(result);
    }
    @GetMapping
    public PageResponse<FeePeriodResponse> list(@AuthenticationPrincipal SessionUser actor,
            @RequestParam(defaultValue = "") String q, @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month, @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "year,desc") String sort,@RequestParam(required=false) String state,
            @RequestParam(required = false) String periodType) {
        return periods.list(actor, q, year, month, status,state, periodType, page, size, sort);
    }
    @GetMapping("/statistics") public Map<String,Long> statistics(@AuthenticationPrincipal SessionUser actor) { return periods.statistics(actor); }
    @PutMapping("/{id}") public FeePeriodResponse update(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id,@Valid @RequestBody UpdateFeePeriodRequest body) { return periods.updateMetadata(actor,id,body); }
    @DeleteMapping("/{id}/items/{feeTypeId}") public ResponseEntity<Void> remove(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id,@PathVariable Long feeTypeId) { periods.removeItem(actor,id,feeTypeId);return ResponseEntity.noContent().build(); }
    @GetMapping("/{id}")
    public FeePeriodDetailResponse detail(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id) { return periods.detail(actor, id); }
    @PostMapping("/{id}/items")
    public ResponseEntity<PeriodFeeItemResponse> addItem(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @Valid @RequestBody AddPeriodFeeItemRequest body) {
        var result = periods.addItem(actor, id, body);
        return ResponseEntity.created(URI.create("/api/fee-periods/" + id + "/items/" + result.feeTypeId())).body(result);
    }
    @GetMapping("/{id}/items/{feeTypeId}")
    public PeriodFeeItemResponse item(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @PathVariable Long feeTypeId) { return periods.item(actor, id, feeTypeId); }
    @PutMapping("/{id}/items/{feeTypeId}")
    public PeriodFeeItemResponse updateItem(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @PathVariable Long feeTypeId, @Valid @RequestBody UpdatePeriodFeeItemRequest body) {
        return periods.updateItem(actor, id, feeTypeId, body.unitPrice(), body.customName());
    }
    @PostMapping("/{id}/close")
    public FeePeriodResponse close(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @RequestBody(required = false) EmptyFeePeriodActionRequest body) {
        return periods.close(actor, id);
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> constraint(DataIntegrityViolationException error) {
        String cause = String.valueOf(error.getMostSpecificCause().getMessage());
        if (cause.contains("uk_fee_periods_year_month") || cause.contains("uk_fee_periods_monthly_general")) return ResponseEntity.status(409).body(new ApiErrorResponse("FEE_PERIOD_EXISTS", "Đã có đợt thu phí tổng hợp cho năm/tháng này", Map.of("month", "Năm/tháng đã có đợt thu phí tổng hợp"), Map.of(), Instant.now()));
        if (cause.contains("uk_period_fee_items_period_type")) return ResponseEntity.status(409).body(new ApiErrorResponse("PERIOD_FEE_ITEM_EXISTS", "Loại phí đã có đơn giá trong đợt", Map.of("feeTypeId", "Loại phí đã được cấu hình"), Map.of(), Instant.now()));
        return ResponseEntity.status(409).body(ApiErrorResponse.of("DATA_CONFLICT", "Dữ liệu đợt thu phí không thỏa điều kiện lưu"));
    }
}
