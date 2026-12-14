package com.bluemoon.modules.fee.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.entity.*;
import com.bluemoon.modules.fee.repository.*;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.modules.utility.repository.UtilityMeterReadingRepository;
import com.bluemoon.security.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

@Service
public class FeePeriodService {
    private final FeePeriodRepository periods;
    private final PeriodFeeItemRepository items;
    private final FeeTypeRepository fees;
    private final UserRepository users;
    private final AdminWriteGuard writes;
    private final EntityManager entities;
    private final UtilityMeterReadingRepository readings;
    public FeePeriodService(FeePeriodRepository periods, PeriodFeeItemRepository items, FeeTypeRepository fees, UserRepository users, AdminWriteGuard writes, EntityManager entities, UtilityMeterReadingRepository readings) {
        this.periods = periods; this.items = items; this.fees = fees; this.users = users; this.writes = writes; this.entities = entities; this.readings = readings;
    }

    @Transactional(readOnly = true)
    public PageResponse<FeePeriodResponse> list(SessionUser actor, String q, Integer year, Integer month, String status, int page, int size, String sort) {
        return list(actor,q,year,month,status,null,null,page,size,sort);
    }
    @Transactional(readOnly=true)
    public PageResponse<FeePeriodResponse> list(SessionUser actor, String q, Integer year, Integer month, String status,String state, int page, int size, String sort) {
        return list(actor,q,year,month,status,state,null,page,size,sort);
    }
    @Transactional(readOnly=true)
    public PageResponse<FeePeriodResponse> list(SessionUser actor, String q, Integer year, Integer month, String status,String state, String periodType, int page, int size, String sort) {
        FeePeriodRules.authorizeRead(actor);
        if (year != null && (year < 1 || year > 9999)) throw QueryUtils.invalid("year", "Năm từ 1 đến 9999");
        if (month != null && (month < 1 || month > 12)) throw QueryUtils.invalid("month", "Tháng từ 1 đến 12");
        if(state!=null && state.isBlank()) state=null;
        if(state!=null && !Set.of("NOT_STARTED","COLLECTING","PAUSED","ENDED").contains(state)) throw QueryUtils.invalid("state","Trạng thái đợt thu không hợp lệ");
        FeePeriodType parsedPeriodType = QueryUtils.parseEnum(periodType, FeePeriodType.class, "periodType", "Loại đợt thu không hợp lệ");
        var pattern = QueryUtils.toLikePattern(q, 150, "q", "Từ khóa tìm kiếm tối đa 150 ký tự", false);
        var pageable = QueryUtils.pageRequest(page, size, sort, Set.of("year", "month", "name", "status", "expectedEndDate", "createdAt", "closedAt", "pricingLockedAt"));
        var yearOrder = pageable.getSort().getOrderFor("year");
        if (yearOrder != null) pageable = PageRequest.of(page, size, Sort.by(yearOrder.getDirection(), "year", "month").and(Sort.by("id")));
        var result=periods.search(pattern,year,month,QueryUtils.parseEnum(status,FeePeriodStatus.class,"status","Trạng thái không hợp lệ"),state,parsedPeriodType,pageable);
        var ids=result.getContent().stream().map(FeePeriod::getId).toList();
        var prices=ids.isEmpty()?java.util.Map.<Long,java.util.List<PeriodFeeItem>>of():items.findConfiguration(ids).stream().collect(java.util.stream.Collectors.groupingBy(i->i.getPeriod().getId()));
        var readingCounts = new java.util.HashMap<Long, Integer>();
        if (!ids.isEmpty()) {
            for (Object[] row : readings.countByPeriodIds(ids)) {
                readingCounts.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
            }
        }
        return PageResponse.from(result.map(p->FeePeriodResponse.from(p,prices.getOrDefault(p.getId(),java.util.List.of()),readingCounts.getOrDefault(p.getId(), 0))));
    }

    @Transactional(readOnly = true)
    public FeePeriodDetailResponse detail(SessionUser actor, Long id) {
        FeePeriodRules.authorizeRead(actor);
        var period = periods.findById(id).orElseThrow(FeePeriodRules::notFound);
        var config=items.findConfiguration(java.util.List.of(id));
        int utilityCount = Math.toIntExact(readings.countByFeePeriodId(id));
        return new FeePeriodDetailResponse(FeePeriodResponse.from(period,config,utilityCount), config.stream().filter(PeriodFeeItem::isApplicable).map(PeriodFeeItemResponse::from).toList());
    }

    @Transactional(readOnly = true)
    public PeriodFeeItemResponse item(SessionUser actor, Long id, Long feeTypeId) {
        FeePeriodRules.authorizeRead(actor);
        if (!periods.existsById(id)) throw FeePeriodRules.notFound();
        return PeriodFeeItemResponse.from(items.findItem(id, feeTypeId).filter(PeriodFeeItem::isApplicable).orElseThrow(FeePeriodRules::itemNotFound));
    }

    @Transactional
    public FeePeriodResponse create(SessionUser actor, CreateFeePeriodRequest body) {
        authorizeWrite(actor);
        if (body.year() == null || body.year() < 1 || body.year() > 9999) throw QueryUtils.invalid("year", "Năm từ 1 đến 9999");
        if (body.month() == null || body.month() < 1 || body.month() > 12) throw QueryUtils.invalid("month", "Tháng từ 1 đến 12");
        FeePeriodType type = body.periodType() == null ? FeePeriodType.MONTHLY_GENERAL : body.periodType();
        validateMetadata(body.name(),body.description());
        String trimmedName = body.name().strip();
        if (type == FeePeriodType.MONTHLY_GENERAL) {
            if (periods.existsByYearAndMonthAndPeriodType(body.year(), body.month(), FeePeriodType.MONTHLY_GENERAL)) throw FeePeriodRules.duplicatePeriod();
        } else if (periods.existsByYearAndMonthAndNameIgnoreCase(body.year(), body.month(), trimmedName)) {
            throw FeePeriodRules.duplicatePeriodName();
        }
        FeePeriodDates.validate(body.dueDate(),body.expectedEndDate(),null);
        if(type == FeePeriodType.MONTHLY_GENERAL && !body.dueDate().isAfter(java.time.YearMonth.of(body.year(),body.month()).atEndOfMonth()))
            throw QueryUtils.invalid("dueDate","Hạn thanh toán phải sau tháng sử dụng dịch vụ");
        if (body.adhocAmount() != null) {
            if (body.items() != null) throw QueryUtils.invalid("items", "Chọn số tiền thu nhanh hoặc danh sách khoản phí chi tiết");
            if (type != FeePeriodType.SPECIAL) {
                throw QueryUtils.invalid("adhocAmount", "Chỉ đợt thu đột xuất mới hỗ trợ nhập số tiền thu ngay khi tạo");
            }
            if (body.adhocAmount().signum() <= 0 || body.adhocAmount().scale() > 2 || body.adhocAmount().precision() - body.adhocAmount().scale() > 13) {
                throw QueryUtils.invalid("adhocAmount", "Số tiền thu phải dương, tối đa 13 chữ số nguyên và 2 chữ số thập phân");
            }
        }
        var period=new FeePeriod(body.year(), body.month(), users.getReferenceById(actor.id()), type);
        period.updateMetadata(trimmedName,normalizeDescription(body.description()));
        period.initializeDates(body.dueDate(),body.expectedEndDate());
        period = periods.saveAndFlush(period);
        if (body.adhocAmount() != null) {
            var extraFee = fees.findByCode("EXTRA_FEE").orElseGet(() ->
                    fees.saveAndFlush(new FeeType("EXTRA_FEE", "Khoản thu đột xuất", "Khoản thu phát sinh đột xuất theo từng đợt riêng (VNĐ/hộ).")));
            String itemLabel = trimmedName.length() > 120 ? trimmedName.substring(0, 120) : trimmedName;
            items.saveAndFlush(new PeriodFeeItem(period, extraFee, body.adhocAmount(), itemLabel));
            return configuredResponse(period);
        }
        if (body.items() != null) {
            if (body.items().size() > 100) throw QueryUtils.invalid("items", "Tối đa 100 khoản phí");
            for (var item : body.items()) {
                if (item == null) throw QueryUtils.invalid("items", "Khoản phí không hợp lệ");
                addItem(actor, period.getId(), item);
            }
        } else if (type == FeePeriodType.MONTHLY_GENERAL) {
            for (var fee : fees.findAll(org.springframework.data.domain.Sort.by("id"))) {
                if (fee.isActive() && fee.getCalculationMethod() != CalculationMethod.BY_METER && !"EXTRA_FEE".equals(fee.getCode()))
                    items.save(new PeriodFeeItem(period, fee, fee.getDefaultUnitPrice()));
            }
            items.flush();
        }
        return configuredResponse(period);
    }

    @Transactional
    public PeriodFeeItemResponse addItem(SessionUser actor, Long id, AddPeriodFeeItemRequest body) {
        authorizeWrite(actor);
        var period = lockConfigurable(id);
        if (period.getPeriodType() == FeePeriodType.UTILITY) {
            throw QueryUtils.invalid("feeTypeId", "Đợt thu Điện – Nước bậc thang chỉ nhập chỉ số từ file Excel, không cấu hình đơn giá cố định");
        }
        FeePeriodRules.validatePrice(body.unitPrice());
        if (body.feeTypeId() == null || body.feeTypeId() <= 0) throw QueryUtils.invalid("feeTypeId", "Vui lòng chọn loại phí");
        var fee = lockActiveFee(body.feeTypeId());
        String customName = normalizeCustomName(period, fee.getCode(), body.customName());
        if (fee.getCalculationMethod() == CalculationMethod.BY_METER) {
            throw QueryUtils.invalid("feeTypeId", "Khoản phí điện/nước sử dụng biểu giá bậc thang và chỉ số công tơ, không cấu hình đơn giá cố định");
        }
        var previous=items.findItem(id,fee.getId()).orElse(null);
        if(previous!=null) {
            entities.refresh(previous,LockModeType.PESSIMISTIC_WRITE);
            if(previous.isApplicable()) throw FeePeriodRules.duplicateItem();
            previous.reapply(body.unitPrice(), customName);items.flush();return PeriodFeeItemResponse.from(previous);
        }
        return PeriodFeeItemResponse.from(items.saveAndFlush(new PeriodFeeItem(period, fee, body.unitPrice(), customName)));
    }

    @Transactional
    public PeriodFeeItemResponse updateItem(SessionUser actor, Long id, Long feeTypeId, BigDecimal price) {
        return updateItem(actor, id, feeTypeId, price, null);
    }

    @Transactional
    public PeriodFeeItemResponse updateItem(SessionUser actor, Long id, Long feeTypeId, BigDecimal price, String rawCustomName) {
        authorizeWrite(actor);
        var period = lockConfigurable(id);
        FeePeriodRules.validatePrice(price);
        var fee = lockActiveFee(feeTypeId);
        String customName = normalizeCustomName(period, fee.getCode(), rawCustomName);
        var item = items.findItem(id, feeTypeId).orElseThrow(FeePeriodRules::itemNotFound);
        entities.refresh(item, LockModeType.PESSIMISTIC_WRITE);
        if(!item.isApplicable()) throw FeePeriodRules.itemNotFound();
        item.updatePrice(price);
        if (rawCustomName != null) item.updateName(customName);
        return PeriodFeeItemResponse.from(items.saveAndFlush(item));
    }

    @Transactional
    public FeePeriodResponse close(SessionUser actor, Long id) {
        authorizeWrite(actor);
        var period = periods.findLockedById(id).orElseThrow(FeePeriodRules::notFound);
        entities.refresh(period, LockModeType.PESSIMISTIC_WRITE);
        if(period.getStatus()==FeePeriodStatus.OPEN && period.getPricingLockedAt()==null) throw FeePeriodRules.error(HttpStatus.CONFLICT,"FEE_PERIOD_NOT_STARTED","Không thể kết thúc đợt thu chưa bắt đầu");
        period.close(Instant.now());
        periods.saveAndFlush(period);
        return configuredResponse(period);
    }

    private FeePeriod lockConfigurable(Long id) {
        var period = periods.findLockedById(id).orElseThrow(FeePeriodRules::notFound);
        entities.refresh(period, LockModeType.PESSIMISTIC_WRITE);
        FeePeriodRules.requireConfigurable(period);
        return period;
    }
    @Transactional
    public FeePeriodResponse changeCollectionPause(SessionUser actor, Long id, boolean paused) {
        authorizeWrite(actor);
        var period = periods.findLockedById(id).orElseThrow(FeePeriodRules::notFound);
        entities.refresh(period, LockModeType.PESSIMISTIC_WRITE);
        FeePeriodRules.requireOpen(period);
        if (period.getCollectionStartedAt() == null)
            throw FeePeriodRules.error(HttpStatus.CONFLICT, "FEE_PERIOD_NOT_STARTED", "Đợt thu chưa bắt đầu");
        period.setCollectionPaused(paused);
        periods.flush();
        return configuredResponse(period);
    }
    @Transactional
    public FeePeriodResponse updateMetadata(SessionUser actor,Long id,UpdateFeePeriodRequest body) {
        authorizeWrite(actor);var period=lockConfigurable(id);validateMetadata(body.name(),body.description());
        period.updateMetadata(body.name().strip(),normalizeDescription(body.description()));periods.flush();return configuredResponse(period);
    }
    @Transactional
    public void removeItem(SessionUser actor,Long id,Long feeId) {
        authorizeWrite(actor);lockConfigurable(id);
        var item=items.findItem(id,feeId).orElseThrow(FeePeriodRules::itemNotFound);entities.refresh(item,LockModeType.PESSIMISTIC_WRITE);
        if(item.isApplicable()) { item.removeFromPeriod();items.flush(); }
    }
    @Transactional(readOnly=true)
    public java.util.Map<String,Long> statistics(SessionUser actor) {
        FeePeriodRules.authorizeRead(actor);var c=periods.statistics();
        return java.util.Map.of("total",c.getTotal(),"notStarted",c.getNotStarted(),"collecting",c.getCollecting(),"paused",c.getPaused(),"ended",c.getEnded());
    }
    private static void validateMetadata(String name,String description) {
        if(name==null || name.isBlank() || name.length()>150) throw QueryUtils.invalid("name","Tên đợt thu bắt buộc, tối đa 150 ký tự");
        if(description!=null && description.length()>500) throw QueryUtils.invalid("description","Mô tả tối đa 500 ký tự");
    }
    private static String normalizeDescription(String value) { return value==null || value.isBlank()?null:value.strip(); }
    private static String normalizeCustomName(FeePeriod period, String feeCode, String raw) {
        if (raw == null || raw.isBlank()) return null;
        if (period.getPeriodType() != FeePeriodType.SPECIAL && !"EXTRA_FEE".equals(feeCode)) {
            throw QueryUtils.invalid("customName", "Chỉ đợt thu đột xuất mới hỗ trợ đặt tên khoản thu riêng");
        }
        String trimmed = raw.strip();
        if (trimmed.length() > 150) {
            throw QueryUtils.invalid("customName", "Tên khoản thu tối đa 150 ký tự");
        }
        return trimmed;
    }
    private FeePeriodResponse configuredResponse(FeePeriod period) {
        return FeePeriodResponse.from(period,items.findConfiguration(java.util.List.of(period.getId())),Math.toIntExact(readings.countByFeePeriodId(period.getId())));
    }
    private FeeType lockActiveFee(Long id) {
        var fee = fees.findLockedById(id).orElseThrow(() -> FeePeriodRules.error(HttpStatus.NOT_FOUND, "FEE_TYPE_NOT_FOUND", "Không tìm thấy loại phí"));
        entities.refresh(fee, LockModeType.PESSIMISTIC_WRITE);
        if (!fee.isActive()) throw FeePeriodRules.error(HttpStatus.CONFLICT, "FEE_TYPE_INACTIVE", "Loại phí đã ngừng sử dụng; không thể cấu hình đơn giá");
        return fee;
    }
    private void authorizeWrite(SessionUser actor) { writes.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được quản lý đợt thu phí"); }
}
