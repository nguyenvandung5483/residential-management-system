package com.bluemoon.common.exception;

import com.bluemoon.common.dto.ApiErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ApiErrorResponse> business(BusinessException error) {
        return ResponseEntity.status(error.status())
                .body(new ApiErrorResponse(error.code(), error.getMessage(), error.fields(), Map.of(), Instant.now()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErrorResponse> validation(MethodArgumentNotValidException error) {
        Map<String, String> fields = new LinkedHashMap<>();
        error.getBindingResult().getFieldErrors().forEach(field -> fields.putIfAbsent(field.getField(), field.getDefaultMessage()));
        return ResponseEntity.badRequest().body(new ApiErrorResponse("VALIDATION_ERROR", "Dữ liệu chưa hợp lệ", fields, Map.of(), Instant.now()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiErrorResponse> invalidJson() {
        return ResponseEntity.badRequest().body(ApiErrorResponse.of("INVALID_REQUEST", "Nội dung yêu cầu chưa hợp lệ"));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiErrorResponse> invalidParameter(MethodArgumentTypeMismatchException error) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse("INVALID_REQUEST", "Tham số chưa hợp lệ",
                Map.of(error.getName(), "Giá trị chưa hợp lệ"), Map.of(), Instant.now()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiErrorResponse> notFound() {
        return ResponseEntity.status(404).body(ApiErrorResponse.of("NOT_FOUND", "Không tìm thấy đường dẫn"));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiErrorResponse> unsupportedMethod() {
        return ResponseEntity.status(405).body(ApiErrorResponse.of("METHOD_NOT_ALLOWED", "Phương thức không được hỗ trợ"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> conflict() {
        return ResponseEntity.status(409).body(ApiErrorResponse.of("DATA_CONFLICT", "Dữ liệu bị trùng hoặc không thỏa điều kiện lưu"));
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<ApiErrorResponse> databaseUnavailable(DataAccessException error) {
        log.error("Database operation failed", error);
        return ResponseEntity.status(503).body(ApiErrorResponse.of("DATABASE_UNAVAILABLE", "Database chưa sẵn sàng. Vui lòng thử lại."));
    }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    ResponseEntity<ApiErrorResponse> businessStatus(org.springframework.web.server.ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(ApiErrorResponse.of("REQUEST_REJECTED",
                error.getReason() == null ? "Yêu cầu không hợp lệ hoặc không có quyền" : error.getReason()));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrorResponse> unexpected(Exception error) {
        log.error("Unexpected API failure", error);
        return ResponseEntity.internalServerError().body(ApiErrorResponse.of("INTERNAL_ERROR", "Máy chủ gặp lỗi. Vui lòng thử lại."));
    }
}
