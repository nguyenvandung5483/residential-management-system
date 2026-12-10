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
        try { return resolveAt(actor, apartmentId, cutoff); }
        catch (BusinessException error) {
            if (apartmentId == null || !error.code().startsWith("INVOICE_")) throw error;
            var fields = new LinkedHashMap<>(error.fields());
            fields.put("apartmentId", apartmentId.toString());
            String code = apartments.findById(apartmentId).map(a -> a.getCode()).orElse(apartmentId.toString());
            fields.put("apartmentCode", code);
            throw new BusinessException(error.status(), error.code(), "Căn " + code + ": " + error.getMessage(), fields);
        }
    }

    public record PendingTime(String id, String householdId, String residentName, String eventType,
                              LocalDate effectiveDate, String reason) {}
    public record CutoffIssue(String apartmentId, String apartmentCode, String code, String message,
                              List<PendingTime> events, List<PayerOption> options) {}
    public record PayerOption(String key, Long householdId, Long userId, Long residentId, String label) {}
    public record PayerPreview(String apartmentCode, String householdId, String payerName) {}
    public record CutoffCheck(Instant cutoff, List<CutoffIssue> issues, List<PayerPreview> payers) {}

    /** Preview only: issuance still revalidates at its fixed actual start time. */
    @Transactional(readOnly=true)
    public CutoffCheck check(SessionUser actor) {
        guard.authorizeManagementRead(actor, "Không có quyền đối chiếu hộ chịu phí");
        Instant cutoff = Instant.now();
        var issues = new ArrayList<CutoffIssue>();
        var payers = new ArrayList<PayerPreview>();
        for (var apartment : apartments.findAll()) {
            try { resolveAt(actor, apartment.getId(), cutoff).ifPresent(r -> payers.add(new PayerPreview(
                    apartment.getCode(), r.householdId().toString(), users.findById(r.responsibleUserId()).orElseThrow().getFullName()))); }
            catch (BusinessException error) {
                if (!error.code().startsWith("INVOICE_")) throw error;
                String date = error.fields().get("effectiveDate");
                var pending = events.listByApartment(apartment.getId()).stream()
                        .filter(e -> date != null && e.effectiveDate()!=null && date.equals(e.effectiveDate().toString()))
                        .filter(e -> e.effectiveAt() == null && isResponsibilityEvent(e))
                        .map(e -> new PendingTime(e.id(), e.householdId(), e.residentName(), e.eventType(), e.effectiveDate(), e.reason())).toList();
                var options="INVOICE_CUTOFF_TIME_AMBIGUOUS".equals(error.code())?payerOptions(apartment.getId(),cutoff):List.<PayerOption>of();
                issues.add(new CutoffIssue(apartment.getId().toString(), apartment.getCode(), error.code(), error.getMessage(), pending,options));
            }
        }
        return new CutoffCheck(cutoff, List.copyOf(issues), List.copyOf(payers));
    }

    @Transactional(readOnly=true)
    public List<PayerOption> choices(SessionUser actor,Long apartmentId,Instant cutoff) {
        try { resolveAt(actor,apartmentId,cutoff); return List.of(); }
        catch(BusinessException error) {
            if(!"INVOICE_CUTOFF_TIME_AMBIGUOUS".equals(error.code()))throw error;
            return payerOptions(apartmentId,cutoff);
        }
    }

    private List<PayerOption> payerOptions(Long apartmentId,Instant cutoff) {
        LocalDate date=cutoff.atZone(ZONE).toLocalDate();
        var options=new LinkedHashMap<String,PayerOption>();
        boolean boundary=false;
        for(var h:households.findHistoryByApartmentId(apartmentId)) {
            if(date.isBefore(h.getMoveInDate()) || (h.getMoveOutDate()!=null && date.isAfter(h.getMoveOutDate())))continue;
            boundary|=date.equals(h.getMoveInDate()) || date.equals(h.getMoveOutDate());
            var states=new LinkedHashMap<Long,State>();
            var sameDay=new HashSet<Long>();
            for(var e:events.listByHousehold(h.getId())) {
                if("MOVE_IN".equals(e.eventType()) && isResponsibilityEvent(e)) {
                    validateContext(e,h);var n=json(e.afterSnapshot());
                    var state=new State(id(n,"userId"),id(n.path("representative"),"residentId"));
                    states.put(state.userId(),state);
                } else if("CHANGE_REPRESENTATIVE".equals(e.eventType()) && !e.effectiveDate().isAfter(date)) {
                    validateContext(e,h);
                    for(var text:new String[]{e.beforeSnapshot(),e.afterSnapshot()}) {
                        var n=json(text);var state=new State(id(n,"accountId"),id(n,"residentId"));
                        states.put(state.userId(),state);
                        if(date.equals(e.effectiveDate()))sameDay.add(state.userId());
                    }
                }
            }
            if(sameDay.isEmpty() && h.getUser()!=null)sameDay.add(h.getUser().getId());
            for(var state:states.values())if(sameDay.contains(state.userId())) {
                accountExists(state);
                String key=h.getId()+":"+state.userId();
                options.put(key,new PayerOption(key,h.getId(),state.userId(),state.residentId(),
                        users.findById(state.userId()).orElseThrow().getFullName()+" · Hộ #"+h.getId()));
            }
        }
        if(boundary)options.put("VACANT",new PayerOption("VACANT",null,null,null,"Không tính tiền (căn hộ trống)"));
        return List.copyOf(options.values());
    }

    private Optional<InvoiceResponsibility> resolveAt(SessionUser actor, Long apartmentId, Instant cutoff) {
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
            if(date.isBefore(start) || (end!=null && date.isAfter(end)))continue;
            var boundaryEvents = events.listByHousehold(h.getId());
            boolean started = date.isAfter(start) || !cutoff.isBefore(boundaryTime(boundaryEvents,"MOVE_IN",start));
            boolean ended = end!=null && (date.isAfter(end)
                    || (date.equals(end) && !cutoff.isBefore(boundaryTime(boundaryEvents,"MOVE_OUT",end))));
            if(started && !ended)candidates.add(h);
        }
        if(candidates.size()>1)throw new BusinessException(HttpStatus.CONFLICT,"INVOICE_RESIDENCE_OVERLAP","Có nhiều hộ cùng hiệu lực tại thời điểm chốt",Map.of());
        if(candidates.isEmpty())return Optional.empty();
        return Optional.of(resolveHousehold(candidates.get(0),cutoff));
    }

    private InvoiceResponsibility resolveHousehold(Household h, Instant cutoff) {
        Long apartmentId=h.getApartment().getId();
        LocalDate date=cutoff.atZone(ZONE).toLocalDate();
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
        var previousEvent = intake;
        var changes=timeline.stream().filter(e->"CHANGE_REPRESENTATIVE".equals(e.eventType()))
                .sorted(Comparator.comparing(ResidenceEventResponse::effectiveDate)
                        .thenComparing(ResidenceEventResponse::effectiveAt, Comparator.nullsFirst(Comparator.naturalOrder()))).toList();
        // A date-only tie cannot be ordered by the time it happened to be recorded.
        for(int i=1;i<changes.size();i++) {
            var a=changes.get(i-1);var b=changes.get(i);
            if(Objects.equals(a.effectiveDate(),b.effectiveDate()) && (a.effectiveAt()==null || b.effectiveAt()==null))
                throw ambiguous(a.effectiveDate());
        }
        for(var e:changes) {
            validateContext(e,h);
            if(e.effectiveDate().equals(lastDate)) {
                if(e.effectiveAt()==null || previousEvent.effectiveAt()==null)throw ambiguous(e.effectiveDate());
                if(!e.effectiveAt().isAfter(previousEvent.effectiveAt()))throw invalid("Thời điểm đổi chủ hộ phải sau biến động trước đó");
            }
            if(e.effectiveDate().isBefore(lastDate) || (h.getMoveOutDate()!=null && e.effectiveDate().isAfter(h.getMoveOutDate())))
                throw invalid("Lịch sử đổi chủ hộ trùng ngày hoặc sai thứ tự hiệu lực");
            if(date.equals(e.effectiveDate()) && e.effectiveAt()==null)throw ambiguous(e.effectiveDate());
            var before=json(e.beforeSnapshot());var next=json(e.afterSnapshot());
            if(id(before,"accountId")!=current.userId() || id(before,"residentId")!=current.residentId())throw invalid("Chuỗi lịch sử đổi chủ hộ bị đứt đoạn");
            if(!"HEAD".equals(before.path("relationship").asText()) || !"HEAD".equals(next.path("relationship").asText()))throw invalid("Snapshot đổi chủ hộ thiếu vai trò chủ hộ");
            current=new State(id(next,"accountId"),id(next,"residentId"));
            if(!Objects.equals(e.residentId(),current.residentId().toString()))throw invalid("Chủ hộ mới không khớp sự kiện");
            accountExists(current);
            if(e.effectiveDate().isBefore(date) || (date.equals(e.effectiveDate()) && !cutoff.isBefore(e.effectiveAt())))selected=current;
            lastDate=e.effectiveDate();
            previousEvent=e;
        }
        if(h.getUser()==null || !h.getUser().getId().equals(current.userId()))throw invalid("Tài khoản hiện tại không khớp chuỗi lịch sử chủ hộ");
        for(var e:timeline)if("TRANSFER_APARTMENT".equals(e.eventType()) || "TRANSFER_HOUSEHOLD".equals(e.eventType()))
            throw missing("Lịch sử chuyển cư trú cần được đối chiếu trước khi xác định trách nhiệm");
        return new InvoiceResponsibility(apartmentId,h.getId(),selected.userId(),selected.residentId(),cutoff);
    }
    /** Every household overlapping the service month keeps its own liability. */
    @Transactional(readOnly=true)
    public List<InvoiceResponsibility> monthly(SessionUser actor, Long apartmentId, YearMonth month) {
        guard.authorizeManagementRead(actor,"Không có quyền đối chiếu hộ chịu phí");
        var result=new ArrayList<InvoiceResponsibility>();
        for(var h:households.findHistoryByApartmentId(apartmentId)) {
            if(h.getMoveInDate()==null || (h.getMoveOutDate()!=null && h.getMoveOutDate().isBefore(h.getMoveInDate())))
                throw invalid("Khoảng cư trú của hộ không hợp lệ");
            if(h.getMoveInDate().isAfter(month.atEndOfMonth()) || (h.getMoveOutDate()!=null && h.getMoveOutDate().isBefore(month.atDay(1))))continue;
            // A moved-out household is resolved from its own history, never from the new occupant.
            LocalDate last=h.getMoveOutDate()!=null && h.getMoveOutDate().isBefore(month.atEndOfMonth())?h.getMoveOutDate():month.atEndOfMonth();
            result.add(resolveHousehold(h,last.plusDays(1).atStartOfDay(ZONE).toInstant().minusNanos(1000)));
        }
        result.sort(Comparator.comparing(InvoiceResponsibility::householdId));
        return List.copyOf(result);
    }

    private record State(Long userId,Long residentId) {}
    private boolean isResponsibilityEvent(ResidenceEventResponse e) {
        if("CHANGE_REPRESENTATIVE".equals(e.eventType()))return true;
        if("MOVE_OUT".equals(e.eventType()))return e.residentId()==null;
        if(!"MOVE_IN".equals(e.eventType()))return false;
        var after=json(e.afterSnapshot());
        return after.has("userId") && "HEAD".equals(after.path("representative").path("relationship").asText());
    }
    private Instant boundaryTime(List<ResidenceEventResponse> timeline,String type,LocalDate date) {
        var matches=timeline.stream().filter(e->type.equals(e.eventType()) && isResponsibilityEvent(e)
                && date.equals(e.effectiveDate())).toList();
        if(matches.size()!=1)throw missing("Thiếu hoặc trùng lịch sử "+type+" của hộ gia đình");
        var time=matches.get(0).effectiveAt();
        if(time==null)throw ambiguous(date);
        if(!date.equals(time.atZone(ZONE).toLocalDate()))throw invalid("Giờ hiệu lực không khớp ngày biến động");
        return time;
    }
    private void accountExists(State state) {
        var account=users.findById(state.userId()).orElseThrow(()->missing("Không tìm thấy tài khoản chủ hộ chịu trách nhiệm"));
        if(account.getRole()!=Role.RESIDENT)throw invalid("Tài khoản chịu trách nhiệm không phải tài khoản cư dân");
        // Active is intentionally ignored: locking an account must not reassign its debt.
    }
    private void validateContext(ResidenceEventResponse e,Household h) {
        if(e.effectiveDate()==null || !Objects.equals(e.householdId(),h.getId().toString())
                || !Objects.equals(e.apartmentId(),h.getApartment().getId().toString()))throw invalid("Ngữ cảnh sự kiện cư trú không khớp");
        if(e.effectiveAt()!=null && !e.effectiveDate().equals(e.effectiveAt().atZone(ZONE).toLocalDate()))
            throw invalid("Giờ hiệu lực không khớp ngày biến động");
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
    private static BusinessException ambiguous(LocalDate date){return new BusinessException(HttpStatus.CONFLICT,"INVOICE_CUTOFF_TIME_AMBIGUOUS","Chưa xác định hộ chịu phí. Vui lòng chọn hộ được tính tiền trong đợt thu này.",Map.of("effectiveDate",date.toString()));}
}
