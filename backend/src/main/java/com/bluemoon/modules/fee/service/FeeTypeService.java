package com.bluemoon.modules.fee.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.entity.FeeType;
import com.bluemoon.modules.fee.repository.FeeTypeRepository;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import java.util.Set;

@Service
public class FeeTypeService {
    private final FeeTypeRepository fees;
    private final AdminWriteGuard writes;

    public FeeTypeService(FeeTypeRepository fees, AdminWriteGuard writes) { this.fees = fees; this.writes = writes; }

    @Transactional(readOnly = true)
    public PageResponse<FeeTypeResponse> list(SessionUser actor, String q, String code, String active, int page, int size, String sort) {
        authorizeRead(actor);
        String pattern = QueryUtils.toLikePattern(q, 120, "q", "Từ khóa tìm kiếm tối đa 120 ký tự", false);
        if (!code.isEmpty() && !Set.of("SERVICE", "MANAGEMENT", "PARKING_MOTORBIKE", "PARKING_CAR", "ELECTRICITY", "WATER", "INTERNET", "MAINTENANCE", "EXTRA_FEE").contains(code))
            throw QueryUtils.invalid("code", "Mã khoản phí không được hỗ trợ");
        Boolean enabled = switch (active) {
            case "" -> null;
            case "true" -> true;
            case "false" -> false;
            default -> throw QueryUtils.invalid("active", "Trạng thái sử dụng phải là true hoặc false");
        };
        var pageable = QueryUtils.pageRequest(page, size, sort, Set.of("code", "name", "active", "createdAt", "updatedAt"));
        return PageResponse.from(fees.search(pattern, code.isEmpty() ? null : code, enabled, pageable).map(FeeTypeResponse::from));
    }

    @Transactional(readOnly = true)
    public FeeTypeResponse detail(SessionUser actor, Long id) {
        authorizeRead(actor);
        return FeeTypeResponse.from(fees.findById(id).orElseThrow(FeeTypeService::notFound));
    }

    @Transactional
    public FeeTypeResponse create(SessionUser actor, CreateFeeTypeRequest body) {
        writes.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được quản lý danh mục phí");
        if (fees.existsByCode(body.code())) throw duplicate("code");
        if (fees.existsByName(body.name())) throw duplicate("name");
        return FeeTypeResponse.from(fees.saveAndFlush(new FeeType(body.code(), body.name(), body.description())));
    }

    @Transactional
    public FeeTypeResponse update(SessionUser actor, Long id, UpdateFeeTypeRequest body) {
        writes.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được quản lý danh mục phí");
        var fee = fees.findLockedById(id).orElseThrow(FeeTypeService::notFound);
        if (fees.existsByNameAndIdNot(body.name(), id)) throw duplicate("name");
        if (body.defaultUnitPrice() != null) {
            if (fee.getCalculationMethod() == com.bluemoon.modules.fee.entity.CalculationMethod.BY_METER)
                throw QueryUtils.invalid("defaultUnitPrice", "Điện–Nước dùng biểu giá bậc thang, vui lòng chỉnh tại Biểu giá điện & nước");
            FeePeriodRules.validatePrice(body.defaultUnitPrice());
        }
        fee.update(body.name(), body.description());
        fee.updateDefaultUnitPrice(body.defaultUnitPrice());
        return FeeTypeResponse.from(fees.saveAndFlush(fee));
    }

    @Transactional
    public FeeTypeResponse changeStatus(SessionUser actor, Long id, boolean active) {
        writes.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được quản lý danh mục phí");
        var fee = fees.findLockedById(id).orElseThrow(FeeTypeService::notFound);
        if (active && "INTERNET".equals(fee.getCode()))
            throw QueryUtils.invalid("active", "Phí Internet / Wifi đã được bỏ khỏi danh mục");
        fee.changeStatus(active);
        return FeeTypeResponse.from(fees.saveAndFlush(fee));
    }

    private static void authorizeRead(SessionUser actor) {
        if (actor == null) throw new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Vui lòng đăng nhập", Map.of());
        if (actor.role() != Role.ADMIN && actor.role() != Role.STAFF)
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Không có quyền xem danh mục phí", Map.of());
    }
    public static BusinessException duplicate(String field) {
        String message = field.equals("code") ? "Mã khoản phí đã được sử dụng" : "Tên khoản phí đã được sử dụng";
        return new BusinessException(HttpStatus.CONFLICT, "FEE_TYPE_" + field.toUpperCase(java.util.Locale.ROOT) + "_TAKEN", message, Map.of(field, message));
    }
    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "FEE_TYPE_NOT_FOUND", "Không tìm thấy loại phí", Map.of());
    }
}
