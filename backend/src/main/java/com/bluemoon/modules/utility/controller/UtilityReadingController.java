package com.bluemoon.modules.utility.controller;

import com.bluemoon.modules.utility.dto.ConfirmUtilityReadingsRequest;
import com.bluemoon.modules.utility.dto.ConfirmUtilityReadingsResponse;
import com.bluemoon.modules.utility.dto.UtilityPreviewResponse;
import com.bluemoon.modules.utility.dto.UtilityReadingRowResponse;
import com.bluemoon.modules.utility.service.UtilityMeterReadingService;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/fee-periods/{periodId}/utility-readings")
public class UtilityReadingController {
    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final UtilityMeterReadingService service;

    public UtilityReadingController(UtilityMeterReadingService service) {
        this.service = service;
    }

    @GetMapping
    public List<UtilityReadingRowResponse> list(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long periodId) {
        return service.listForPeriod(actor, periodId);
    }

    @GetMapping("/template")
    public ResponseEntity<byte[]> template(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long periodId) {
        byte[] content = service.generateTemplate(actor, periodId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(XLSX_MEDIA_TYPE);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("mau-chi-so-dien-nuoc-ky-" + periodId + ".xlsx")
                .build());
        return ResponseEntity.ok().headers(headers).body(content);
    }

    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UtilityPreviewResponse preview(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long periodId,
            @RequestParam("file") MultipartFile file) {
        return service.preview(actor, periodId, file);
    }

    @PostMapping("/confirm")
    public ConfirmUtilityReadingsResponse confirm(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long periodId,
            @Valid @RequestBody ConfirmUtilityReadingsRequest body) {
        return service.confirm(actor, periodId, body);
    }
}
