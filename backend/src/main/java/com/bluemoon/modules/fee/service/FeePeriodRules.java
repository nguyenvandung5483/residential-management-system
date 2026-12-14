package com.bluemoon.modules.fee.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.fee.entity.*;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.security.SessionUser;
import org.springframework.http.HttpStatus;
import java.math.BigDecimal;
import java.util.Map;

final class FeePeriodRules {
    private FeePeriodRules() {}
    static void authorizeRead(SessionUser actor) {
        if (actor == null) throw error(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Vui lòng đăng nhập");
        if (actor.role() != Role.ADMIN && actor.role() != Role.STAFF)
            throw error(HttpStatus.FORBIDDEN, "FORBIDDEN", "Không có quyền quản lý đợt thu phí");
    }
    static void requireOpen(FeePeriod period) {
        if (period.getStatus() != FeePeriodStatus.OPEN) throw error(HttpStatus.CONFLICT, "FEE_PERIOD_CLOSED", "Đợt thu phí đã kết thúc");
    }
    static void requireNotPaused(FeePeriod period) {
        if(period.isCollectionPaused()) throw error(HttpStatus.CONFLICT,"FEE_PERIOD_PAUSED","Đợt thu đang tạm dừng. Hãy dùng thao tác Tiếp tục thu phí.");
    }
    static void requireConfigurable(FeePeriod period) {
        requireOpen(period);
        if(period.getCollectionStartedAt()!=null) throw error(HttpStatus.CONFLICT,"FEE_PERIOD_STARTED","Đợt thu đã bắt đầu, không thể thay đổi khoản phí hoặc đơn giá");
        if (period.getPricingLockedAt() != null) throw error(HttpStatus.CONFLICT, "FEE_PERIOD_PRICING_LOCKED", "Đơn giá đợt thu phí đã bị khóa");
    }
    static void validatePrice(BigDecimal price) {
        if (price == null || price.signum() <= 0 || price.scale() > 2 || price.precision() - price.scale() > 13)
            throw QueryUtils.invalid("unitPrice", "Đơn giá phải dương, tối đa 13 chữ số nguyên và 2 chữ số thập phân");
    }
    static BusinessException notFound() { return error(HttpStatus.NOT_FOUND, "FEE_PERIOD_NOT_FOUND", "Không tìm thấy đợt thu phí"); }
    static BusinessException itemNotFound() { return error(HttpStatus.NOT_FOUND, "PERIOD_FEE_ITEM_NOT_FOUND", "Không tìm thấy đơn giá loại phí trong đợt"); }
    static BusinessException duplicatePeriod() {
        return new BusinessException(HttpStatus.CONFLICT, "FEE_PERIOD_EXISTS", "Đã có đợt thu phí tổng hợp cho năm/tháng này", Map.of("month", "Năm/tháng đã có đợt thu phí tổng hợp"));
    }
    static BusinessException duplicatePeriodName() {
        return new BusinessException(HttpStatus.CONFLICT, "FEE_PERIOD_NAME_EXISTS", "Tên đợt thu này đã tồn tại trong tháng/năm đã chọn", Map.of("name", "Tên đợt thu bị trùng trong cùng tháng/năm"));
    }
    static BusinessException duplicateItem() {
        return new BusinessException(HttpStatus.CONFLICT, "PERIOD_FEE_ITEM_EXISTS", "Loại phí đã có đơn giá trong đợt", Map.of("feeTypeId", "Loại phí đã được cấu hình"));
    }
    static BusinessException error(HttpStatus status, String code, String message) { return new BusinessException(status, code, message, Map.of()); }
}
