package com.bluemoon.modules.household.controller;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.service.HouseholdContactService;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.household.entity.HouseholdStatus;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.resident.entity.ResidentStatus;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.resident.service.ResidentService;
import com.bluemoon.modules.resident.dto.UpdateResidentRequest;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import com.bluemoon.modules.user.entity.Role;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/residence-requests")
public class ResidenceRequestController {
    private final JdbcTemplate jdbc;
    private final HouseholdContactService contacts;
    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final ResidentService residentService;
    private final AdminWriteGuard guard;
    private final ObjectMapper mapper;
    public ResidenceRequestController(JdbcTemplate jdbc, HouseholdContactService contacts, HouseholdRepository households,
            ResidentRepository residents, ResidentService residentService, AdminWriteGuard guard, ObjectMapper mapper) {
        this.jdbc=jdbc; this.contacts=contacts; this.households=households; this.residents=residents;
        this.residentService=residentService; this.guard=guard; this.mapper=mapper;
    }

    public record Details(@NotBlank @Size(max=120) String fullName, @PastOrPresent LocalDate dateOfBirth,
            Gender gender, @NotBlank @Size(max=60) String relationship,
            @Pattern(regexp="[A-Za-z0-9]{8,20}") String nationalId, @NotNull ResidentStatus status) {
        public Details {
            fullName=fullName==null?null:fullName.strip();
            relationship=relationship==null?null:relationship.strip();
            nationalId=nationalId==null||nationalId.isBlank()?null:nationalId.strip().toUpperCase(java.util.Locale.ROOT);
        }
        static Details from(Resident resident) { return new Details(resident.getFullName(),resident.getDateOfBirth(),resident.getGender(),resident.getRelationship(),resident.getNationalId(),resident.getStatus()); }
        @JsonAnySetter public void reject(String field,Object value) { throw new IllegalArgumentException("Unsupported resident request field"); }
        @Override public String toString() { return "Details[REDACTED]"; }
    }
    public record Submission(@NotNull @Positive Long residentId, @NotBlank @Size(max=500) String reason,
            @Valid @NotNull Details data) {
        @JsonAnySetter public void reject(String field,Object value) { throw new IllegalArgumentException("Unsupported request field"); }
        @Override public String toString() { return "Submission[REDACTED]"; }
    }
    public record Decision(@NotNull Boolean approved, @Size(max=500) String note) {
        @JsonAnySetter public void reject(String field,Object value) { throw new IllegalArgumentException("Unsupported decision field"); }
    }

    @GetMapping("/members/{id}") @Transactional
    public Details member(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id) {
        return Details.from(ownMember(actor,id));
    }

    private Resident ownMember(SessionUser actor, Long id) {
        var household=contacts.lockOwnHousehold(actor);
        var member=residents.findLockedById(id).orElseThrow(ResidenceRequestController::notFound);
        if (member.getHousehold()==null || !member.getHousehold().getId().equals(household.getId()) || member.getStatus()==ResidentStatus.MOVED_OUT) throw notFound();
        return member;
    }

    @PostMapping @ResponseStatus(HttpStatus.CREATED) @Transactional
    public Map<String,String> submit(@AuthenticationPrincipal SessionUser actor,@Valid @RequestBody Submission body) throws Exception {
        var member=ownMember(actor,body.residentId());
        if (body.reason().isBlank() || body.data().status()==ResidentStatus.MOVED_OUT) throw invalid("Yêu cầu này không dùng để chuyển thành viên đi");
        if (body.data().dateOfBirth()!=null && body.data().dateOfBirth().isAfter(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")))) throw invalid("Ngày sinh không được ở tương lai");
        if (!"HEAD".equals(member.getRelationship()) && ("HEAD".equalsIgnoreCase(body.data().relationship()) || "Chủ hộ".equalsIgnoreCase(body.data().relationship()))) throw invalid("Phải dùng nghiệp vụ đổi chủ hộ");
        if ("HEAD".equals(member.getRelationship()) && !"HEAD".equals(body.data().relationship())) throw invalid("Không thể bỏ vai trò chủ hộ trong yêu cầu sửa hồ sơ");
        jdbc.update("insert into residence_requests(household_id,resident_id,request_data,before_snapshot,reason,requested_by) values(?,?,?,?,?,?)",
                member.getHousehold().getId(),member.getId(),mapper.writeValueAsString(body.data()),mapper.writeValueAsString(Details.from(member)),body.reason().strip(),actor.id());
        return Map.of("status","PENDING");
    }

    @GetMapping @Transactional
    public List<Map<String,Object>> list(@AuthenticationPrincipal SessionUser actor,@RequestParam(defaultValue="0") @Min(0) int page) {
        if (page<0 || page>1000000) throw invalid("Trang không hợp lệ");
        String fields="select cast(q.id as char) id, cast(q.resident_id as char) residentId, r.full_name residentName, q.request_data data, q.reason, q.status, q.review_note reviewNote, q.created_at createdAt from residence_requests q join residents r on r.id=q.resident_id ";
        if (actor.role()==Role.RESIDENT) {
            var household=contacts.lockOwnHousehold(actor);
            return jdbc.queryForList(fields+"where q.household_id=? and q.requested_by=? order by q.id desc limit 20 offset ?",household.getId(),actor.id(),page*20);
        }
        guard.authorizeManagement(actor,"Chỉ Ban quản trị được xét duyệt");
        return jdbc.queryForList(fields+"order by q.id desc limit 20 offset ?",page*20);
    }

    @PutMapping("/{id}/review") @Transactional
    public Map<String,String> review(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id,@Valid @RequestBody Decision decision) throws Exception {
        guard.authorizeManagement(actor,"Chỉ Ban quản trị được xét duyệt");
        var found=jdbc.queryForList("select * from residence_requests where id=? for update",id);
        if(found.isEmpty()) throw notFound();
        var request=found.get(0);
        if(!"PENDING".equals(request.get("status"))) throw conflict("Yêu cầu đã được xử lý");
        String note=decision.note()==null?null:decision.note().strip();
        if(!decision.approved() && (note==null||note.isBlank())) throw invalid("Vui lòng nhập lý do từ chối");
        if(decision.approved()) {
            var household=households.findLockedById(((Number)request.get("household_id")).longValue()).orElseThrow(ResidenceRequestController::notFound);
            if(household.getStatus()!=HouseholdStatus.ACTIVE || household.getUser()==null || !household.getUser().getId().equals(((Number)request.get("requested_by")).longValue())) throw conflict("Hộ hoặc chủ hộ đã thay đổi; cần gửi yêu cầu mới");
            var member=residents.findLockedById(((Number)request.get("resident_id")).longValue()).orElseThrow(ResidenceRequestController::notFound);
            if(member.getHousehold()==null || !member.getHousehold().getId().equals(household.getId()) || member.getStatus()==ResidentStatus.MOVED_OUT) throw conflict("Thành viên không còn thuộc hộ");
            var before=mapper.readValue(String.valueOf(request.get("before_snapshot")),Details.class);
            if(!Details.from(member).equals(before)) throw conflict("Thông tin đã thay đổi sau khi gửi; cần gửi yêu cầu mới");
            var data=mapper.readValue(String.valueOf(request.get("request_data")),Details.class);
            residentService.updateReviewed(actor,member.getId(),new UpdateResidentRequest(data.fullName(),data.dateOfBirth(),data.gender(),data.relationship(),member.getPhone(),data.nationalId(),data.status(),member.getNote()));
            if ("HEAD".equals(data.relationship())) {
                // Keep the account display name consistent without duplicating contact phones.
                jdbc.update("update users set full_name=?,updated_at=UTC_TIMESTAMP(6) where id=?",data.fullName(),household.getUser().getId());
            }
        }
        String status=decision.approved()?"APPROVED":"REJECTED";
        jdbc.update("update residence_requests set status=?,reviewed_by=?,review_note=?,reviewed_at=UTC_TIMESTAMP(6) where id=?",status,actor.id(),note,id);
        return Map.of("status",status);
    }

    @PutMapping("/{id}/cancel") @Transactional
    public Map<String,String> cancel(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id) {
        var household=contacts.lockOwnHousehold(actor);
        int changed=jdbc.update("update residence_requests set status='CANCELLED' where id=? and household_id=? and requested_by=? and status='PENDING'",id,household.getId(),actor.id());
        if(changed!=1) throw conflict("Không thể hủy yêu cầu này");
        return Map.of("status","CANCELLED");
    }
    private static BusinessException notFound() { return new BusinessException(HttpStatus.NOT_FOUND,"REQUEST_NOT_FOUND","Không tìm thấy yêu cầu hoặc thành viên",Map.of()); }
    private static BusinessException invalid(String message) { return new BusinessException(HttpStatus.BAD_REQUEST,"INVALID_REQUEST",message,Map.of()); }
    private static BusinessException conflict(String message) { return new BusinessException(HttpStatus.CONFLICT,"REQUEST_CONFLICT",message,Map.of()); }
}
