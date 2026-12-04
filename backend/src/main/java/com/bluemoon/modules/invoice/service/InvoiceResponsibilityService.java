package com.bluemoon.modules.invoice.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.household.dto.ResidenceEventResponse;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.household.service.ResidenceEventService;
import com.bluemoon.modules.invoice.dto.InvoiceResponsibility;
import com.bluemoon.modules.resident.service.ResidentValidator;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
public class InvoiceResponsibilityService {
    private static final ZoneId ZONE = ResidentValidator.VIETNAM_ZONE;
    private final ApartmentRepository apartments;
    private final HouseholdRepository households;
    private final ResidenceEventService events;
    private final UserRepository users;
    private final AdminWriteGuard guard;
    private final ObjectMapper mapper;

    public InvoiceResponsibilityService(ApartmentRepository apartments, HouseholdRepository households,
            ResidenceEventService events, UserRepository users, AdminWriteGuard guard, ObjectMapper mapper) {
        this.apartments=apartments;this.households=households;this.events=events;
        this.users=users;this.guard=guard;this.mapper=mapper;
    }

    /** Caller supplies the fixed actual collection start, never the current time on a retry.
     * This read-only resolver does not issue invoices or lock a financial period.
     */
    @Transactional(readOnly=true)
    public Optional<InvoiceResponsibility> resolve(SessionUser actor, Long apartmentId, Instant cutoff) {
        guard.authorizeManagementRead(actor,"Không có quyền xác định hộ chịu trách nhiệm thanh toán");
        if(apartmentId==null || apartmentId<=0)throw QueryUtils.invalid("apartmentId","Căn hộ không hợp lệ");
        if(cutoff==null)throw QueryUtils.invalid("cutoff","Thiếu thời điểm bắt đầu thu phí");
        LocalDate date;
        try {date=cutoff.atZone(ZONE).toLocalDate();}
        catch(DateTimeException ex){throw QueryUtils.invalid("cutoff","Thời điểm chốt không hợp lệ");}
        if(date.getYear()<1 || date.getYear()>9999)throw QueryUtils.invalid("cutoff","Thời điểm chốt không hợp lệ");
        if(!apartments.existsById(apartmentId))throw new BusinessException(HttpStatus.NOT_FOUND,"APARTMENT_NOT_FOUND","Không tìm thấy căn hộ",Map.of());
        var history=households.findHistoryByApartmentId(apartmentId);
        var candidates=new ArrayList<Household>();
        for(var h:history) {
            var start=h.getMoveInDate();var end=h.getMoveOutDate();
            if(start==null || (end!=null && end.isBefore(start)))throw invalid("Khoảng cư trú của hộ không hợp lệ");
            if(date.equals(start) || date.equals(end))throw ambiguous();
            if(date.isAfter(start) && (end==null || date.isBefore(end)))candidates.add(h);
        }
        if(candidates.size()>1)throw new BusinessException(HttpStatus.CONFLICT,"INVOICE_RESIDENCE_OVERLAP","Có nhiều hộ cùng hiệu lực tại thời điểm chốt",Map.of());
        if(candidates.isEmpty())return Optional.empty();
        var h=candidates.get(0);
        var timeline=events.listByHousehold(h.getId());
        State current=null, selected=null;LocalDate lastDate=null;
        var intakes=new ArrayList<ResidenceEventResponse>();
        for(var e:timeline) {
            if("MOVE_IN".equals(e.eventType())) {
                var after=json(e.afterSnapshot());
                // Intake emits one snapshot per member; only the HEAD establishes responsibility.
                if(after.has("userId") && "HEAD".equals(after.path("representative").path("relationship").asText()))intakes.add(e);
            }
        }
        if(intakes.size()!=1)throw missing("Thiếu hoặc trùng lịch sử tài khoản khi tiếp nhận hộ");
        var intake=intakes.get(0);validateContext(intake,h);
        var after=json(intake.afterSnapshot());
        if(!intake.effectiveDate().equals(h.getMoveInDate()) || id(after,"householdId")!=h.getId().longValue()
                || id(after,"apartmentId")!=apartmentId.longValue())throw invalid("Lịch sử tiếp nhận không khớp hộ/căn hộ/ngày chuyển vào");
        if(!"HEAD".equals(after.path("representative").path("relationship").asText()))throw invalid("Snapshot tiếp nhận thiếu vai trò chủ hộ");
        current=new State(id(after,"userId"),id(after.path("representative"),"residentId"));
        if(!Objects.equals(intake.residentId(),current.residentId().toString()))throw invalid("Chủ hộ trong lịch sử tiếp nhận không khớp");
        accountExists(current);selected=current;lastDate=intake.effectiveDate();
        var changes=timeline.stream().filter(e->"CHANGE_REPRESENTATIVE".equals(e.eventType()))
                .sorted(Comparator.comparing(ResidenceEventResponse::effectiveDate)).toList();
        for(var e:changes) {
            validateContext(e,h);
            if(!e.effectiveDate().isAfter(lastDate) || (h.getMoveOutDate()!=null && e.effectiveDate().isAfter(h.getMoveOutDate())))
                throw invalid("Lịch sử đổi chủ hộ trùng ngày hoặc sai thứ tự hiệu lực");
            if(date.equals(e.effectiveDate()))throw ambiguous();
            var before=json(e.beforeSnapshot());var next=json(e.afterSnapshot());
            if(id(before,"accountId")!=current.userId() || id(before,"residentId")!=current.residentId())throw invalid("Chuỗi lịch sử đổi chủ hộ bị đứt đoạn");
            if(!"HEAD".equals(before.path("relationship").asText()) || !"HEAD".equals(next.path("relationship").asText()))throw invalid("Snapshot đổi chủ hộ thiếu vai trò chủ hộ");
            current=new State(id(next,"accountId"),id(next,"residentId"));
            if(!Objects.equals(e.residentId(),current.residentId().toString()))throw invalid("Chủ hộ mới không khớp sự kiện");
            accountExists(current);
            if(e.effectiveDate().isBefore(date))selected=current;
            lastDate=e.effectiveDate();
        }
        if(h.getUser()==null || !h.getUser().getId().equals(current.userId()))throw invalid("Tài khoản hiện tại không khớp chuỗi lịch sử chủ hộ");
        for(var e:timeline)if("TRANSFER_APARTMENT".equals(e.eventType()) || "TRANSFER_HOUSEHOLD".equals(e.eventType()))
            throw missing("Lịch sử chuyển cư trú cần được đối chiếu trước khi xác định trách nhiệm");
        return Optional.of(new InvoiceResponsibility(apartmentId,h.getId(),selected.userId(),selected.residentId(),cutoff));
    }
    private record State(Long userId,Long residentId) {}
    private void accountExists(State state) {
        var account=users.findById(state.userId()).orElseThrow(()->missing("Không tìm thấy tài khoản chủ hộ chịu trách nhiệm"));
        if(account.getRole()!=Role.RESIDENT)throw invalid("Tài khoản chịu trách nhiệm không phải tài khoản cư dân");
        // Active is intentionally ignored: locking an account must not reassign its debt.
    }
    private void validateContext(ResidenceEventResponse e,Household h) {
        if(e.effectiveDate()==null || !Objects.equals(e.householdId(),h.getId().toString())
                || !Objects.equals(e.apartmentId(),h.getApartment().getId().toString()))throw invalid("Ngữ cảnh sự kiện cư trú không khớp");
    }
    private JsonNode json(String text) {
        try {var n=mapper.readTree(text==null?"null":text);if(n!=null && n.isObject())return n;}
        catch(com.fasterxml.jackson.core.JsonProcessingException ignored) {}
        throw missing("Thiếu hoặc sai snapshot lịch sử cư trú");
    }
    private long id(JsonNode n,String field) {
        var v=n.path(field);if(v.isIntegralNumber() && v.canConvertToLong() && v.longValue()>0)return v.longValue();
        if(v.isTextual())try {long x=Long.parseLong(v.textValue());if(x>0)return x;}catch(NumberFormatException ignored) {}
        throw missing("Thiếu định danh trong lịch sử cư trú: "+field);
    }
    private static BusinessException missing(String message){return new BusinessException(HttpStatus.CONFLICT,"INVOICE_RESPONSIBILITY_HISTORY_MISSING",message,Map.of());}
    private static BusinessException invalid(String message){return new BusinessException(HttpStatus.CONFLICT,"INVOICE_RESPONSIBILITY_HISTORY_INVALID",message,Map.of());}
    private static BusinessException ambiguous(){return new BusinessException(HttpStatus.CONFLICT,"INVOICE_CUTOFF_TIME_AMBIGUOUS","Ngày chuyển cư trú hoặc đổi chủ hộ trùng ngày chốt; lịch sử chưa có giờ hiệu lực để xác định chính xác",Map.of());}
}
