package com.bluemoon.common;

import com.bluemoon.common.exception.BusinessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class QueryUtils {
    private QueryUtils() {}

    public static String optional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public static String toLikePattern(String q, int maxLength, String fieldName, String tooLongMessage, boolean uppercase) {
        if (q != null && q.length() > maxLength) {
            throw invalid(fieldName, tooLongMessage);
        }
        if (q == null || q.isBlank()) {
            return null;
        }
        String stripped = q.strip();
        String normalized = uppercase ? stripped.toUpperCase(Locale.ROOT) : stripped.toLowerCase(Locale.ROOT);
        return "%" + normalized.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    public static Pageable pageRequest(int page, int size, String sort, Set<String> allowedFields) {
        if (page < 0 || size < 1 || size > 100) {
            throw invalid("page", "Trang từ 0; số bản ghi mỗi trang từ 1 đến 100");
        }
        String[] order = sort.split(",", -1);
        if (order.length != 2 || !allowedFields.contains(order[0]) || !Set.of("asc", "desc").contains(order[1])) {
            throw invalid("sort", "Thứ tự sắp xếp chưa hợp lệ");
        }
        Sort sorting = Sort.by(Sort.Direction.fromString(order[1]), order[0]).and(Sort.by("id"));
        return PageRequest.of(page, size, sorting);
    }

    public static <E extends Enum<E>> E parseEnum(String value, Class<E> enumType, String field, String message) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return Enum.valueOf(enumType, value);
        } catch (IllegalArgumentException error) {
            throw invalid(field, message);
        }
    }

    public static BusinessException invalid(String field, String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, Map.of(field, message));
    }
}
