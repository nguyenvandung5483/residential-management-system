package com.bluemoon.modules.resident.service;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class ResidentValidator {
    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ResidentRepository residents;

    public ResidentValidator(ResidentRepository residents) {
        this.residents = residents;
    }

    public void validateForActiveHousehold(
            LocalDate birthDate,
            Gender gender,
            String relationship,
            boolean allowHead,
            String identityNumber,
            Long excludeResidentId,
            String prefix) {
        if (birthDate == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Vui lòng nhập ngày sinh", Map.of(prefix + "birthDate", "Vui lòng nhập ngày sinh"));
        }
        LocalDate today = LocalDate.now(VIETNAM_ZONE);
        if (birthDate.isAfter(today)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Ngày sinh không được ở tương lai", Map.of(prefix + "birthDate", "Ngày sinh không được ở tương lai"));
        }
        if (gender == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Vui lòng chọn giới tính", Map.of(prefix + "gender", "Vui lòng chọn giới tính"));
        }
        if (!allowHead && isHeadRelationship(relationship)) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "MULTIPLE_HEAD_NOT_ALLOWED",
                    "Không thể thêm hoặc gán vai trò Chủ hộ thứ hai tại đây; hãy sử dụng chức năng Đổi chủ hộ",
                    Map.of(prefix + "relationship", "Không thể gán vai trò Chủ hộ trực tiếp tại đây"));
        }
        if (identityNumber == null || !identityNumber.matches("[0-9]{12}")) {
            throw com.bluemoon.common.QueryUtils.invalid(prefix + "identityNumber", "Số định danh phải gồm đúng 12 chữ số");
        }
        if (identityNumber != null) {
            boolean duplicate = excludeResidentId == null
                    ? residents.existsByIdentityNumber(identityNumber)
                    : residents.existsByIdentityNumberAndIdNot(identityNumber, excludeResidentId);
            if (duplicate) {
                throw new BusinessException(HttpStatus.CONFLICT, "RESIDENT_IDENTITY_NUMBER_TAKEN",
                        "Số định danh đã tồn tại, cần xử lý tái tiếp nhận hoặc chuyển hộ để giữ lịch sử",
                        Map.of(prefix + "identityNumber", "Số định danh đã tồn tại trong hệ thống"));
            }
        }
    }

    public static String normalizeRelationship(String relationship, boolean keepHead) {
        if (relationship == null) {
            return null;
        }
        String trimmed = relationship.strip();
        if (keepHead || isHeadRelationship(trimmed)) {
            return Resident.HEAD_RELATIONSHIP;
        }
        return trimmed;
    }

    public static boolean isHeadRelationship(String relationship) {
        if (relationship == null) {
            return false;
        }
        String normalized = relationship.strip().toUpperCase(Locale.ROOT);
        return Resident.HEAD_RELATIONSHIP.equals(normalized)
                || "CHỦ HỘ".equals(normalized)
                || "CHU HO".equals(normalized);
    }
}
