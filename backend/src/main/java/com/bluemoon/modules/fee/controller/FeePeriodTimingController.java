package com.bluemoon.modules.fee.controller;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.service.FeePeriodTimingService;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fee-periods/{id}/timing")
public class FeePeriodTimingController {
    private final FeePeriodTimingService timing;
    public FeePeriodTimingController(FeePeriodTimingService timing) { this.timing=timing; }
    @GetMapping public PeriodTimingResponse detail(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id) { return timing.detail(actor,id); }
    @PutMapping public PeriodTimingResponse update(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id,@Valid @RequestBody UpdatePeriodTimingRequest body) { return timing.update(actor,id,body); }
    @GetMapping("/history") public PageResponse<PeriodTimingChangeResponse> history(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) { return timing.history(actor,id,page,size); }
}
