package com.bluemoon.modules.household.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.dto.ConfirmResidenceTimeRequest;
import com.bluemoon.modules.resident.service.ResidentValidator;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
public class ResidenceEffectiveTimeService {
    private final JdbcTemplate jdbc;
    private final AdminWriteGuard guard;
    private final ObjectMapper mapper;
    public ResidenceEffectiveTimeService(JdbcTemplate jdbc, AdminWriteGuard guard, ObjectMapper mapper) {
        this.jdbc=jdbc;this.guard=guard;this.mapper=mapper;
    }

    /** Confirm unknown legacy times without changing snapshots or issued invoices. */
    @Transactional
    public void confirm(SessionUser actor, Long eventId, ConfirmResidenceTimeRequest request) {
        guard.authorizeManagement(actor,"Không có quyền xác nhận thời điểm cư trú");
        if(request==null || request.effectiveAt()==null)throw QueryUtils.invalid("effectiveAt","Thiếu thời điểm hiệu lực");
        String reason=request.reason()==null?"":request.reason().strip();
        if(reason.isEmpty() || reason.length()>500)throw QueryUtils.invalid("reason","Lý do xác nhận phải có từ 1 đến 500 ký tự");
        var rows=jdbc.queryForList("SELECT * FROM residence_events WHERE id=? FOR UPDATE",eventId);
        if(rows.isEmpty())throw new BusinessException(HttpStatus.NOT_FOUND,"RESIDENCE_EVENT_NOT_FOUND","Không tìm thấy biến động cư trú",Map.of());
        var row=rows.get(0);
        if(row.get("effective_at")!=null)throw new BusinessException(HttpStatus.CONFLICT,"RESIDENCE_TIME_ALREADY_CONFIRMED","Thời điểm này đã được xác nhận. Hãy tải lại dữ liệu để đối chiếu.",Map.of());
        var date=((java.sql.Date)row.get("effective_date")).toLocalDate();
        var time=request.effectiveAt();
        if(!date.equals(time.atZone(ResidentValidator.VIETNAM_ZONE).toLocalDate()) || time.isAfter(Instant.now()))
            throw QueryUtils.invalid("effectiveAt","Giờ hiệu lực phải thuộc ngày biến động theo giờ Việt Nam và không ở tương lai");
        String type=(String)row.get("event_type");
        boolean supported="CHANGE_REPRESENTATIVE".equals(type) || ("MOVE_OUT".equals(type) && row.get("resident_id")==null);
        if("MOVE_IN".equals(type)) {
            try {
                var after=mapper.readTree((String)row.get("after_snapshot"));
                supported=after!=null && after.has("userId") && "HEAD".equals(after.path("representative").path("relationship").asText());
            } catch (Exception ignored) { supported=false; }
        }
        if(!supported || row.get("household_id")==null)throw QueryUtils.invalid("eventId","Biến động không xác định hộ chịu phí");
        // Serialize confirmations for this apartment, including touching household intervals.
        jdbc.queryForList("SELECT id FROM apartments WHERE id=? FOR UPDATE",row.get("apartment_id"));
        var sqlTime=LocalDateTime.ofInstant(time,ZoneOffset.UTC);
        jdbc.update("UPDATE residence_events SET effective_at=? WHERE id=?",sqlTime,eventId);
        validateKnownTimes(row.get("apartment_id"));
        jdbc.update("INSERT INTO residence_effective_time_confirmations(residence_event_id,effective_at,reason,confirmed_by) VALUES(?,?,?,?)",
                eventId,sqlTime,reason,actor.id());
    }

    private void validateKnownTimes(Object apartmentId) {
        var households=jdbc.queryForList("SELECT id,move_in_date,move_out_date FROM households WHERE apartment_id=?",apartmentId);
        var intervals=new ArrayList<Instant[]>();
        for(var h:households) {
            var events=jdbc.queryForList("SELECT * FROM residence_events WHERE household_id=? ORDER BY effective_date,effective_at,id",h.get("id"));
            Instant start=null,end=null;
            var transitions=new ArrayList<TimedTransition>();
            for(var event:events) {
                if(event.get("effective_at")==null)continue;
                String type=(String)event.get("event_type");
                if(!Set.of("MOVE_IN","MOVE_OUT","CHANGE_REPRESENTATIVE").contains(type))continue;
                if("MOVE_IN".equals(type)) {
                    try { var n=mapper.readTree((String)event.get("after_snapshot"));
                        if(n==null || !n.has("userId") || !"HEAD".equals(n.path("representative").path("relationship").asText()))continue;
                    } catch(Exception ignored) { continue; }
                }
                if("MOVE_OUT".equals(type) && event.get("resident_id")!=null)continue;
                Instant at=timestamp(event.get("effective_at"));
                Long beforeAccount=null,afterAccount=null;
                if("CHANGE_REPRESENTATIVE".equals(type)) {
                    try {
                        beforeAccount=mapper.readTree((String)event.get("before_snapshot")).path("accountId").asLong();
                        afterAccount=mapper.readTree((String)event.get("after_snapshot")).path("accountId").asLong();
                    } catch(Exception ignored) { /* The responsibility resolver separately validates snapshots. */ }
                }
                transitions.add(new TimedTransition(type,at,beforeAccount,afterAccount));
                if("MOVE_IN".equals(type))start=at;
                if("MOVE_OUT".equals(type))end=at;
            }
            for(var a:transitions)for(var b:transitions) {
                if(a==b)continue;
                boolean mustPrecede="MOVE_IN".equals(a.type()) || "MOVE_OUT".equals(b.type())
                        || (a.afterAccount()!=null && a.afterAccount()>0 && a.afterAccount().equals(b.beforeAccount()));
                if(mustPrecede && !a.at().isBefore(b.at()))
                    throw QueryUtils.invalid("effectiveAt","Giờ hiệu lực không đúng thứ tự tiếp nhận, đổi chủ hộ và chuyển đi trong hồ sơ");
            }
            // With a date-only boundary compare only the interval guaranteed to be occupied.
            // This detects overlap without inventing an exact time on the ambiguous day.
            Instant occupiedFrom=start!=null?start:((java.sql.Date)h.get("move_in_date")).toLocalDate()
                    .plusDays(1).atStartOfDay(ResidentValidator.VIETNAM_ZONE).toInstant();
            Instant occupiedUntil=end!=null?end:h.get("move_out_date")==null?null
                    :((java.sql.Date)h.get("move_out_date")).toLocalDate().atStartOfDay(ResidentValidator.VIETNAM_ZONE).toInstant();
            if(occupiedUntil==null || occupiedFrom.isBefore(occupiedUntil))intervals.add(new Instant[]{occupiedFrom,occupiedUntil});
        }
        for(int i=0;i<intervals.size();i++)for(int j=i+1;j<intervals.size();j++) {
            var a=intervals.get(i);var b=intervals.get(j);
            if((a[1]==null || b[0].isBefore(a[1])) && (b[1]==null || a[0].isBefore(b[1])))
                throw QueryUtils.invalid("effectiveAt","Thời điểm này làm hai hộ cùng cư trú trong một căn hộ. Hãy đối chiếu giờ bàn giao.");
        }
    }
    private record TimedTransition(String type,Instant at,Long beforeAccount,Long afterAccount) {}
    private Instant timestamp(Object value) {
        return value instanceof LocalDateTime t?t.toInstant(ZoneOffset.UTC):((java.sql.Timestamp)value).toLocalDateTime().toInstant(ZoneOffset.UTC);
    }
}
