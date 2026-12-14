package com.bluemoon.modules.utility.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.utility.dto.UpdateUtilityTariffsRequest;
import com.bluemoon.modules.utility.dto.UtilityTariffResponse;
import com.bluemoon.modules.utility.entity.UtilityTariff;
import com.bluemoon.modules.utility.entity.UtilityType;
import com.bluemoon.modules.utility.repository.UtilityTariffRepository;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UtilityTariffService {
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final UtilityTariffRepository tariffs;
    private final AdminWriteGuard guard;

    public UtilityTariffService(UtilityTariffRepository tariffs, AdminWriteGuard guard) {
        this.tariffs = tariffs;
        this.guard = guard;
    }

    @Transactional(readOnly = true)
    public List<UtilityTariffResponse> listAll(SessionUser actor) {
        if (actor == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Vui lòng đăng nhập", Map.of());
        }
        return List.of(
                UtilityTariffResponse.from(
                        UtilityType.ELECTRICITY,
                        tariffs.findByUtilityTypeAndActiveTrueOrderByTierOrderAscIdAsc(UtilityType.ELECTRICITY)),
                UtilityTariffResponse.from(
                        UtilityType.WATER,
                        tariffs.findByUtilityTypeAndActiveTrueOrderByTierOrderAscIdAsc(UtilityType.WATER)));
    }

    @Transactional
    public UtilityTariffResponse update(SessionUser actor, UtilityType type, UpdateUtilityTariffsRequest body) {
        if (actor == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Vui lòng đăng nhập", Map.of());
        }
        if (actor.role() != Role.ADMIN) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN",
                    "Chỉ Quản trị viên mới có quyền cập nhật biểu giá điện, nước",
                    Map.of());
        }
        guard.authorizeManagement(actor, "Không có quyền cập nhật biểu giá điện, nước");

        if (body == null || body.tiers() == null || body.tiers().isEmpty()) {
            throw QueryUtils.invalid("tiers", "Phải có ít nhất một bậc giá");
        }
        if (body.vatRate() == null || body.vatRate().signum() < 0 || body.vatRate().compareTo(new BigDecimal("100")) > 0) {
            throw QueryUtils.invalid("vatRate", "Thuế VAT phải từ 0 đến 100%");
        }
        if (body.envFeeRate() == null || body.envFeeRate().signum() < 0 || body.envFeeRate().compareTo(new BigDecimal("100")) > 0) {
            throw QueryUtils.invalid("envFeeRate", "Phí BVMT phải từ 0 đến 100%");
        }

        List<UpdateUtilityTariffsRequest.TierInput> tiers = body.tiers();
        for (int i = 0; i < tiers.size(); i++) {
            var t = tiers.get(i);
            String prefix = "tiers[" + i + "].";
            if (t.fromValue() == null || t.fromValue().signum() < 0) {
                throw QueryUtils.invalid(prefix + "fromValue", "Mức bắt đầu phải >= 0");
            }
            if (t.unitPrice() == null || t.unitPrice().signum() <= 0) {
                throw QueryUtils.invalid(prefix + "unitPrice", "Đơn giá phải lớn hơn 0");
            }
            if (i == 0 && t.fromValue().setScale(2, RoundingMode.HALF_UP).compareTo(BigDecimal.ZERO.setScale(2)) != 0) {
                throw QueryUtils.invalid(prefix + "fromValue", "Bậc 1 phải bắt đầu từ 0");
            }
            if (i > 0) {
                var prev = tiers.get(i - 1);
                if (prev.toValue() == null) {
                    throw QueryUtils.invalid("tiers[" + (i - 1) + "].toValue", "Chỉ bậc cuối cùng mới được bỏ trống giới hạn trên");
                }
                if (t.fromValue().setScale(2, RoundingMode.HALF_UP)
                        .compareTo(prev.toValue().setScale(2, RoundingMode.HALF_UP)) != 0) {
                    throw QueryUtils.invalid(
                            prefix + "fromValue",
                            "Các bậc phải liên tục, mức bắt đầu bậc " + (i + 1) + " phải bằng mức kết thúc bậc " + i);
                }
            }
            boolean last = (i == tiers.size() - 1);
            if (!last) {
                if (t.toValue() == null) {
                    throw QueryUtils.invalid(prefix + "toValue", "Chỉ bậc cao nhất mới được để trống mức tối đa");
                }
                if (t.toValue().compareTo(t.fromValue()) <= 0) {
                    throw QueryUtils.invalid(prefix + "toValue", "Mức kết thúc phải lớn hơn mức bắt đầu");
                }
            } else if (t.toValue() != null) {
                throw QueryUtils.invalid(prefix + "toValue", "Bậc cuối cùng phải để trống (không giới hạn)");
            }
        }

        LocalDate today = LocalDate.now(VIETNAM_ZONE);
        List<UtilityTariff> current = tariffs.findByUtilityTypeAndActiveTrueOrderByTierOrderAscIdAsc(type);
        for (UtilityTariff old : current) {
            old.deactivate(today);
        }
        tariffs.saveAllAndFlush(current);

        List<UtilityTariff> next = new ArrayList<>();
        for (int i = 0; i < tiers.size(); i++) {
            var input = tiers.get(i);
            next.add(new UtilityTariff(
                    type,
                    i + 1,
                    input.fromValue(),
                    input.toValue(),
                    input.unitPrice(),
                    body.vatRate(),
                    body.envFeeRate(),
                    today,
                    null));
        }
        List<UtilityTariff> saved = tariffs.saveAllAndFlush(next);
        return UtilityTariffResponse.from(type, saved);
    }
}
