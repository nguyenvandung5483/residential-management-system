package com.bluemoon.modules.apartment.service;

import org.springframework.http.HttpStatus;
import java.util.Map;

public class ApartmentException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final Map<String, String> fields;
    public ApartmentException(HttpStatus status, String code, String message, Map<String, String> fields) {
        super(message);
        this.status = status;
        this.code = code;
        this.fields = fields;
    }
    public HttpStatus status() { return status; }
    public String code() { return code; }
    public Map<String, String> fields() { return fields; }
    public static ApartmentException duplicateCode() {
        return new ApartmentException(HttpStatus.CONFLICT, "APARTMENT_CODE_TAKEN", "Mã căn hộ đã được sử dụng", Map.of("code", "Mã căn hộ đã được sử dụng"));
    }
}
