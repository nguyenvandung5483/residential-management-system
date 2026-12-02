package com.bluemoon.modules.household.controller;

import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.household.dto.ApartmentCandidateResponse;
import com.bluemoon.modules.household.dto.CreateHouseholdRequest;
import com.bluemoon.modules.household.dto.HouseholdDetailResponse;
import com.bluemoon.modules.household.service.HouseholdService;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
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
    private final Validator validator;

    public HouseholdIntakeController(HouseholdService households, Validator validator) {
        this.households = households;
        this.validator = validator;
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

    @PostMapping("/validate")
    public ResponseEntity<Void> validateStep(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam int step,
            @RequestBody CreateHouseholdRequest body) {
        if (step < 0 || step > 2) {
            throw com.bluemoon.common.QueryUtils.invalid("step", "Bước kiểm tra chưa hợp lệ");
        }
        var errors = new java.util.LinkedHashMap<String, String>();
        for (var violation : validator.validate(body)) {
            String field = violation.getPropertyPath().toString();
            int fieldStep = field.startsWith("members") ? 2
                    : field.startsWith("representative") || field.startsWith("account") ? 1 : 0;
            if (fieldStep <= step) errors.putIfAbsent(field, violation.getMessage());
        }
        if (!errors.isEmpty()) {
            throw new com.bluemoon.common.exception.BusinessException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Vui lòng sửa thông tin được đánh dấu trước khi tiếp tục", errors);
        }
        households.validateIntakeStep(actor, body, step);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> constraint(DataIntegrityViolationException error) {
        return HouseholdController.mapConstraintViolation(error);
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    ResponseEntity<ApiErrorResponse> invalidPayload(
            org.springframework.http.converter.HttpMessageNotReadableException error) {
        // Return a field path, never the submitted value (which may be a password or identity).
        Throwable cause = error.getCause();
        while (cause != null && !(cause instanceof com.fasterxml.jackson.databind.JsonMappingException)) {
            cause = cause.getCause();
        }
        var fields = new java.util.LinkedHashMap<String, String>();
        if (cause instanceof com.fasterxml.jackson.databind.JsonMappingException mapping) {
            var path = new StringBuilder();
            for (var part : mapping.getPath()) {
                if (part.getFieldName() != null) {
                    if (!path.isEmpty()) path.append('.');
                    path.append(part.getFieldName());
                } else if (part.getIndex() >= 0) {
                    path.append('[').append(part.getIndex()).append(']');
                }
            }
            if (!path.isEmpty()) fields.put(path.toString(), "Giá trị hoặc định dạng không hợp lệ. Vui lòng kiểm tra lại trường này.");
        }
        return ResponseEntity.badRequest().body(new ApiErrorResponse("INVALID_REQUEST",
                fields.isEmpty() ? "Dữ liệu gửi lên không đúng định dạng. Vui lòng tải lại biểu mẫu và thử lại."
                        : "Vui lòng sửa thông tin được đánh dấu trước khi tiếp tục",
                fields, java.util.Map.of(), java.time.Instant.now()));
    }
}
