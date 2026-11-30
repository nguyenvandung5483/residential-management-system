package com.bluemoon.modules.resident.service;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.resident.entity.ResidentStatus;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

@Component
public class ResidentValidator {
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final ResidentRepository residents;

    public ResidentValidator(ResidentRepository residents) {
        this.residents = residents;
    }

    public ResidentStatus validateForActiveHousehold(LocalDate dateOfBirth, ResidentStatus requestedStatus,
            String nationalId, Long excludeResidentId, String prefix) {
        if (dateOfBirth != null) {
            LocalDate today = LocalDate.now(VIETNAM_ZONE);
            if (dateOfBirth.isAfter(today)) {
                String field = prefix + "dateOfBirth";
                throw new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Ngày sinh không được ở tương lai", Map.of(field, "Ngày sinh không được ở tương lai"));
            }
        }
        ResidentStatus effectiveStatus = requestedStatus == null ? ResidentStatus.RESIDING : requestedStatus;
        if (effectiveStatus == ResidentStatus.MOVED_OUT) {
            String field = prefix + "status";
            throw new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Không thể đặt trạng thái đã chuyển đi trong biểu mẫu hồ sơ",
                    Map.of(field, "Trạng thái cư trú phải là Đang cư trú, Tạm trú hoặc Tạm vắng"));
        }
        if (nationalId != null) {
            boolean exists = excludeResidentId == null
                    ? residents.existsByNationalId(nationalId)
                    : residents.existsByNationalIdAndIdNot(nationalId, excludeResidentId);
            if (exists) {
                String field = prefix + "nationalId";
                throw new BusinessException(HttpStatus.CONFLICT, "RESIDENT_NATIONAL_ID_TAKEN",
                        "Số CCCD/định danh đã được sử dụng", Map.of(field, "Số CCCD/định danh đã được sử dụng"));
            }
        }
        return effectiveStatus;
    }
}
