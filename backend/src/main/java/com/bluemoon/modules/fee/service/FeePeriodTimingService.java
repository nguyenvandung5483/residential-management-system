package com.bluemoon.modules.fee.service;
import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.entity.*;
import com.bluemoon.modules.fee.repository.*;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.*;
import jakarta.persistence.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.Objects;

@Service
public class FeePeriodTimingService {
    private final FeePeriodRepository periods;private final FeePeriodTimingChangeRepository changes;
    private final UserRepository users;private final AdminWriteGuard writes;private final EntityManager em;
    public FeePeriodTimingService(FeePeriodRepository periods,FeePeriodTimingChangeRepository changes,UserRepository users,AdminWriteGuard writes,EntityManager em) {
        this.periods=periods;this.changes=changes;this.users=users;this.writes=writes;this.em=em;
    }
    @Transactional(readOnly=true) public PeriodTimingResponse detail(SessionUser actor,Long id) {
        FeePeriodRules.authorizeRead(actor);return response(periods.findById(id).orElseThrow(FeePeriodRules::notFound));
    }
    @Transactional(readOnly=true) public PageResponse<PeriodTimingChangeResponse> history(SessionUser actor,Long id,int page,int size) {
        FeePeriodRules.authorizeRead(actor);if(!periods.existsById(id))throw FeePeriodRules.notFound();
        if(page<0)throw QueryUtils.invalid("page","Trang không âm");if(size<1||size>100)throw QueryUtils.invalid("size","Kích thước trang từ 1 đến 100");
        return PageResponse.from(changes.findByPeriodId(id,PageRequest.of(page,size,Sort.by(Sort.Direction.DESC,"id"))).map(PeriodTimingChangeResponse::from));
    }
    @Transactional public PeriodTimingResponse update(SessionUser actor,Long id,UpdatePeriodTimingRequest body) {
        writes.authorizeManagement(actor,"Không có quyền chỉnh sửa thời gian đợt thu");var p=lock(id);FeePeriodRules.requireOpen(p);
        if(!Long.toString(p.getTimingRevision()).equals(body.expectedRevision()))throw FeePeriodRules.error(HttpStatus.CONFLICT,"PERIOD_TIMING_CHANGED","Thời gian đã thay đổi. Vui lòng tải lại trước khi lưu.");
        boolean started=p.getPricingLockedAt()!=null;
        var due=body.dueDate()==null?p.getDueDate():body.dueDate();
        validateServiceDeadline(p,due);
        if(started&&!Objects.equals(due,p.getDueDate()))throw FeePeriodRules.error(HttpStatus.CONFLICT,"FEE_PERIOD_DEADLINE_LOCKED","Không được thay đổi hạn thanh toán khi đang thu phí");
        FeePeriodDates.validate(due,body.expectedEndDate(),p.getCollectionStartedAt());
        String reason=body.reason()==null?null:body.reason().strip();if(reason!=null&&reason.length()>500)throw QueryUtils.invalid("reason","Lý do tối đa 500 ký tự");
        if(Objects.equals(due,p.getDueDate())&&Objects.equals(body.expectedEndDate(),p.getExpectedEndDate()))return response(p);
        var oldEnd=p.getExpectedEndDate();var oldDue=p.getDueDate();p.changeDates(due,body.expectedEndDate());
        changes.saveAndFlush(new FeePeriodTimingChange(p,oldEnd,p.getExpectedEndDate(),oldDue,reason==null||reason.isEmpty()?null:reason,users.getReferenceById(actor.id())));
        return response(p);
    }
    /** Preparation for Phase 11 only; requires its outer issuance transaction. */
    @Transactional(propagation=Propagation.MANDATORY) public PeriodTimingResponse requireReady(SessionUser actor,Long id) {
        writes.authorizeManagement(actor,"Không có quyền quản lý đợt thu");var p=lock(id);FeePeriodRules.requireOpen(p);FeePeriodRules.requireNotPaused(p);
        validateServiceDeadline(p,p.getDueDate());
        FeePeriodDates.validate(p.getDueDate(),p.getExpectedEndDate(),p.getCollectionStartedAt());return response(p);
    }
    @Transactional(propagation=Propagation.MANDATORY) public FeePeriodResponse startForIssuance(SessionUser actor,Long id) {
        writes.authorizeManagement(actor,"Không có quyền bắt đầu thu phí");var p=lock(id);FeePeriodRules.requireOpen(p);FeePeriodRules.requireNotPaused(p);
        FeePeriodDates.validate(p.getDueDate(),p.getExpectedEndDate(),p.getCollectionStartedAt());
        if(p.getPricingLockedAt()==null)throw FeePeriodRules.error(HttpStatus.CONFLICT,"PRICING_NOT_LOCKED","Cần khóa đơn giá khi bắt đầu thu phí");
        if(p.getPeriodType()==FeePeriodType.MONTHLY_GENERAL && p.isHouseholdMonthlyBilling() && !java.time.LocalDate.now(com.bluemoon.modules.resident.service.ResidentValidator.VIETNAM_ZONE).isAfter(java.time.YearMonth.of(p.getYear(),p.getMonth()).atEndOfMonth()))
            throw FeePeriodRules.error(HttpStatus.CONFLICT,"SERVICE_MONTH_NOT_ENDED","Chỉ bắt đầu thu sau khi tháng sử dụng dịch vụ kết thúc");
        p.startCollection(Instant.now());periods.flush();return FeePeriodResponse.from(p);
    }
    private FeePeriod lock(Long id){var p=periods.findLockedById(id).orElseThrow(FeePeriodRules::notFound);em.refresh(p,LockModeType.PESSIMISTIC_WRITE);return p;}
    private void validateServiceDeadline(FeePeriod p,LocalDate due) {
        if(p.getPeriodType()==FeePeriodType.MONTHLY_GENERAL && p.isHouseholdMonthlyBilling() && due!=null && !due.isAfter(YearMonth.of(p.getYear(),p.getMonth()).atEndOfMonth()))
            throw com.bluemoon.common.QueryUtils.invalid("dueDate","Hạn thanh toán phải sau tháng sử dụng dịch vụ");
    }
    private PeriodTimingResponse response(FeePeriod p){
        boolean pending=p.getPricingLockedAt()==null;String reason=p.getStatus()==FeePeriodStatus.CLOSED?"Đợt thu đã kết thúc":!pending&&p.getDueDate()==null?"Thiếu hạn thanh toán lịch sử, cần đối chiếu dữ liệu":null;
        return new PeriodTimingResponse(p.getId().toString(),Long.toString(p.getTimingRevision()),p.getCollectionStartedAt(),p.getDueDate(),p.getExpectedEndDate(),p.getClosedAt(),reason==null,reason==null&&pending,reason);
    }
}
