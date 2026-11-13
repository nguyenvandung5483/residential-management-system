package com.bluemoon.common.dto;

import java.time.Instant;
import java.util.Map;

public record ApiErrorResponse(String code, String message, Map<String, String> fieldErrors,
                               Map<String, Object> details, Instant timestamp) {
    public static ApiErrorResponse of(String code, String message) {
        return new ApiErrorResponse(code, message, Map.of(), Map.of(), Instant.now());
    }
}
