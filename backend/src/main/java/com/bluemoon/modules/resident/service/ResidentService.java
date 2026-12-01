package com.bluemoon.modules.resident.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.entity.HouseholdStatus;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.resident.dto.CreateResidentRequest;
import com.bluemoon.modules.resident.dto.ResidentResponse;
import com.bluemoon.modules.resident.dto.UpdateResidentRequest;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.entity.ResidentStatus;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import java.util.Set;

@Service
public class ResidentService {
    private static final Set<String> SORT_FIELDS = Set.of("fullName", "dateOfBirth", "status", "createdAt", "updatedAt");
    private final ResidentRepository residents;
    private final HouseholdRepository households;
    private final ResidentValidator validator;
    private final AdminWriteGuard adminGuard;

    public ResidentService(ResidentRepository residents, HouseholdRepository households,
            ResidentValidator validator, AdminWriteGuard adminGuard) {
        this.residents = residents;
        this.households = households;
        this.validator = validator;
        this.adminGuard = adminGuard;
    }

    @Transactional(readOnly = true)
    public PageResponse<ResidentResponse> list(SessionUser actor, String q, Long apartmentId, Long householdId,
            String status, int page, int size, String sort) {
        String pattern = QueryUtils.toLikePattern(q, 120, "q", "Từ khóa tìm kiếm tối đa 120 ký tự", false);
        ResidentStatus filterStatus = QueryUtils.parseEnum(status, ResidentStatus.class,
                "status", "Trạng thái cư trú chưa hợp lệ");
        var pageable = QueryUtils.pageRequest(page, size, sort, SORT_FIELDS);
        Long ownerId = null;
        return PageResponse.from(residents.search(pattern, apartmentId, householdId, filterStatus, ownerId, pageable)
                .map(ResidentResponse::from));
    }

    @Transactional(readOnly = true)
    public ResidentResponse detail(SessionUser actor, Long id) {
        var resident = residents.findDetailedById(id).orElseThrow(ResidentService::notFound);

        return ResidentResponse.from(resident);
    }

    @Transactional
    public ResidentResponse create(SessionUser actor, CreateResidentRequest body) {
        adminGuard.authorizeAdmin(actor, "Chỉ quản trị viên được thêm cư dân");
        return createMember(body);
    }

    @Transactional
    public ResidentResponse createReviewed(SessionUser actor, CreateResidentRequest body) {
        adminGuard.authorizeManagement(actor, "Chỉ Ban quản trị được xét duyệt thêm thành viên");
        return createMember(body);
    }

    private ResidentResponse createMember(CreateResidentRequest body) {
        if (body.relationship() != null && ("HEAD".equalsIgnoreCase(body.relationship()) || "Chủ hộ".equalsIgnoreCase(body.relationship()))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "HEAD_REQUIRES_INTAKE", "Không thể thêm chủ hộ qua biểu mẫu thành viên", Map.of());
        }
        var household = households.findLockedById(body.householdId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND",
                        "Không tìm thấy hộ gia đình", Map.of("householdId", "Không tìm thấy hộ gia đình")));
        if (household.getStatus() != HouseholdStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "HOUSEHOLD_INACTIVE",
                    "Hộ gia đình đã ngừng cư trú, không thể thêm thành viên",
                    Map.of("householdId", "Hộ gia đình đã ngừng cư trú"));
        }
        ResidentStatus effectiveStatus = validator.validateForActiveHousehold(
                body.dateOfBirth(), body.status(), body.nationalId(), null, "");
        var resident = new Resident(
                household,
                body.fullName(),
                body.dateOfBirth(),
                body.gender(),
                body.relationship(),
                body.phone(),
                body.nationalId(),
                effectiveStatus,
                body.note()
        );
        residents.saveAndFlush(resident);
        return ResidentResponse.from(residents.findDetailedById(resident.getId()).orElse(resident));
    }

    @Transactional
    public ResidentResponse update(SessionUser actor, Long id, UpdateResidentRequest body) {
        adminGuard.authorizeAdmin(actor, "Chỉ quản trị viên được sửa thông tin cư dân");
        return applyUpdate(id, body);
    }

    @Transactional
    public ResidentResponse updateReviewed(SessionUser actor, Long id, UpdateResidentRequest body) {
        adminGuard.authorizeManagement(actor, "Chỉ Ban quản trị được xét duyệt");
        return applyUpdate(id, body);
    }

    private ResidentResponse applyUpdate(Long id, UpdateResidentRequest body) {
        var resident = residents.findLockedById(id).orElseThrow(ResidentService::notFound);
        if (resident.getStatus() == ResidentStatus.MOVED_OUT) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "RESIDENT_MOVED_OUT",
                    "Cư dân đã chuyển đi, không thể chỉnh sửa tại đây", Map.of());
        }
        ResidentStatus effectiveStatus = validator.validateForActiveHousehold(
                body.dateOfBirth(), body.status(), body.nationalId(), id, "");

        var household = resident.getHousehold();
        boolean isRep = household != null && household.getRepresentative() != null
                && household.getRepresentative().getId().equals(resident.getId());
        if (!isRep && ("HEAD".equalsIgnoreCase(body.relationship()) || "Chủ hộ".equalsIgnoreCase(body.relationship()))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "HEAD_REQUIRES_INTAKE", "Phải dùng nghiệp vụ đổi chủ hộ", Map.of());
        }
        String effectiveRelationship = isRep ? "HEAD" : body.relationship();

        resident.updateProfile(
                body.fullName(),
                body.dateOfBirth(),
                body.gender(),
                effectiveRelationship,
                body.phone(),
                body.nationalId(),
                effectiveStatus,
                body.note()
        );
        residents.saveAndFlush(resident);
        return ResidentResponse.from(residents.findDetailedById(resident.getId()).orElse(resident));
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "RESIDENT_NOT_FOUND", "Không tìm thấy cư dân", Map.of());
    }
}
