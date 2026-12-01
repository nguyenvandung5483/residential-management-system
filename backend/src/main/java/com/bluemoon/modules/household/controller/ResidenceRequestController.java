package com.bluemoon.modules.household.controller;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.household.service.HouseholdContactService;
import com.bluemoon.modules.household.service.ResidenceEventService;
import com.bluemoon.modules.resident.dto.CreateResidentRequest;
import com.bluemoon.modules.resident.dto.UpdateResidentRequest;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.resident.service.ResidentService;
import com.bluemoon.modules.resident.service.ResidentValidator;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/residence-requests")
public class ResidenceRequestController {
    private final JdbcTemplate jdbc;
    private final HouseholdContactService contacts;
    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final ResidentService residentService;
    private final ResidenceEventService events;
    private final AdminWriteGuard guard;
    private final ObjectMapper mapper;

    public ResidenceRequestController(
            JdbcTemplate jdbc,
            HouseholdContactService contacts,
            HouseholdRepository households,
            ResidentRepository residents,
            ResidentService residentService,
            ResidenceEventService events,
            AdminWriteGuard guard,
            ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.contacts = contacts;
        this.households = households;
        this.residents = residents;
        this.residentService = residentService;
        this.events = events;
        this.guard = guard;
        this.mapper = mapper;
    }

    public record Details(
            @NotBlank @Size(max = 120) String fullName,
            @NotNull @PastOrPresent LocalDate birthDate,
            @NotNull Gender gender,
            @NotBlank @Size(max = 60) String relationship,
            @Pattern(regexp = "[A-Za-z0-9]{8,20}") String identityNumber) {
        public Details {
            fullName = fullName == null ? null : fullName.strip();
            relationship = relationship == null ? null : relationship.strip();
            identityNumber = identityNumber == null || identityNumber.isBlank()
                    ? null
                    : identityNumber.strip().toUpperCase(Locale.ROOT);
        }

        static Details from(Resident resident) {
            return new Details(
                    resident.getFullName(),
                    resident.getBirthDate(),
                    resident.getGender(),
                    resident.getRelationship(),
                    resident.getIdentityNumber());
        }

        @JsonAnySetter
        public void reject(String field, Object value) {
            throw new IllegalArgumentException("Unsupported resident request field: " + field);
        }

        @Override
        public String toString() { return "Details[REDACTED]"; }
    }

    public record Submission(
            @NotNull @Positive Long residentId,
            @NotBlank @Size(max = 500) String reason,
            @Valid @NotNull Details data) {
        @JsonAnySetter
        public void reject(String field, Object value) {
            throw new IllegalArgumentException("Unsupported request field: " + field);
        }

        @Override
        public String toString() { return "Submission[REDACTED]"; }
    }

    public record Decision(@NotNull Boolean approved, @Size(max = 500) String note) {
        @JsonAnySetter
        public void reject(String field, Object value) {
            throw new IllegalArgumentException("Unsupported decision field: " + field);
        }
    }

    public record Addition(
            @NotBlank @Size(max = 500) String reason,
            @Valid @NotNull Details data,
            @Pattern(regexp = "\\+?[0-9]{7,15}") String phone,
            @NotNull @PastOrPresent LocalDate startDate,
            @Size(max = 255) String note) {
        public Addition {
            phone = phone == null || phone.isBlank() ? null : phone.strip();
            note = note == null || note.isBlank() ? null : note.strip();
        }

        @JsonAnySetter
        public void reject(String field, Object value) {
            throw new IllegalArgumentException("Unsupported addition field: " + field);
        }

        @Override
        public String toString() { return "Addition[REDACTED]"; }
    }

    @PostMapping("/add-member")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, String> addMember(
            @AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody Addition body) throws Exception {
        var household = contacts.lockOwnHousehold(actor);
        validateAddition(body.data());
        validateStartDate(body, household.getMoveInDate());
        if (body.data().identityNumber() != null
                && residents.existsByIdentityNumberAndActiveTrue(body.data().identityNumber())) {
            throw conflict("Số CCCD/định danh đã được sử dụng bởi nhân khẩu đang cư trú");
        }
        jdbc.update(
                "insert into residence_requests(household_id,resident_id,request_type,request_data,before_snapshot,reason,requested_by) values(?,null,'ADD_RESIDENT',?,'{}',?,?)",
                household.getId(),
                mapper.writeValueAsString(body),
                body.reason().strip(),
                actor.id());
        return Map.of("status", "PENDING");
    }

    private void validateAddition(Details data) {
        if (ResidentValidator.isHeadRelationship(data.relationship())) {
            throw invalid("Không thể thêm chủ hộ qua yêu cầu thêm thành viên");
        }
        if (data.birthDate().isAfter(LocalDate.now(ResidentValidator.VIETNAM_ZONE))) {
            throw invalid("Ngày sinh không được ở tương lai");
        }
    }

    private void validateStartDate(Addition addition, LocalDate householdMoveIn) {
        if (addition.startDate() == null) {
            throw conflict("Yêu cầu thiếu ngày bắt đầu sinh sống; vui lòng hủy và gửi lại");
        }
        if (addition.startDate().isAfter(LocalDate.now(ResidentValidator.VIETNAM_ZONE))) {
            throw invalid("Ngày bắt đầu sinh sống không được ở tương lai");
        }
        if (householdMoveIn != null && addition.startDate().isBefore(householdMoveIn)) {
            throw invalid("Ngày bắt đầu sinh sống không được trước ngày hộ chuyển vào");
        }
        if (addition.startDate().isBefore(addition.data().birthDate())) {
            throw invalid("Ngày bắt đầu sinh sống không được trước ngày sinh");
        }
    }

    @GetMapping("/members/{id}")
    @Transactional
    public Details member(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id) {
        return Details.from(ownMember(actor, id));
    }

    private Resident ownMember(SessionUser actor, Long id) {
        var household = contacts.lockOwnHousehold(actor);
        var member = residents.findByIdForUpdate(id).orElseThrow(ResidenceRequestController::notFound);
        if (!member.getHousehold().getId().equals(household.getId()) || !member.isActive()) {
            throw notFound();
        }
        return member;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, String> submit(
            @AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody Submission body) throws Exception {
        var member = ownMember(actor, body.residentId());
        if (body.reason().isBlank()) {
            throw invalid("Vui lòng nhập lý do cập nhật");
        }
        if (body.data().birthDate().isAfter(LocalDate.now(ResidentValidator.VIETNAM_ZONE))) {
            throw invalid("Ngày sinh không được ở tương lai");
        }
        if (!member.isHead() && ResidentValidator.isHeadRelationship(body.data().relationship())) {
            throw invalid("Phải dùng nghiệp vụ đổi chủ hộ");
        }
        if (member.isHead() && !ResidentValidator.isHeadRelationship(body.data().relationship())) {
            throw invalid("Không thể bỏ vai trò chủ hộ trong yêu cầu sửa hồ sơ");
        }
        if (body.data().identityNumber() != null
                && residents.existsByIdentityNumberAndActiveTrueAndIdNot(body.data().identityNumber(), member.getId())) {
            throw conflict("Số CCCD/định danh đã được sử dụng bởi nhân khẩu đang cư trú");
        }
        String normalizedRelationship = ResidentValidator.normalizeRelationship(
                body.data().relationship(), member.isHead());
        Details normalizedData = new Details(
                body.data().fullName(),
                body.data().birthDate(),
                body.data().gender(),
                normalizedRelationship,
                body.data().identityNumber());
        jdbc.update(
                "insert into residence_requests(household_id,resident_id,request_data,before_snapshot,reason,requested_by) values(?,?,?,?,?,?)",
                member.getHousehold().getId(),
                member.getId(),
                mapper.writeValueAsString(normalizedData),
                mapper.writeValueAsString(Details.from(member)),
                body.reason().strip(),
                actor.id());
        return Map.of("status", "PENDING");
    }

    @GetMapping
    @Transactional
    public List<Map<String, Object>> list(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam(defaultValue = "0") @Min(0) int page) {
        if (page < 0 || page > 1000000) {
            throw invalid("Trang không hợp lệ");
        }
        String fields = "select cast(q.id as char) id, cast(q.resident_id as char) residentId, q.request_type requestType, coalesce(r.full_name, JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.data.fullName'))) residentName, q.request_data data, q.reason, q.status, q.review_note reviewNote, q.created_at createdAt from residence_requests q left join residents r on r.id=q.resident_id ";
        if (actor.role() == Role.RESIDENT) {
            var household = contacts.lockOwnHousehold(actor);
            return jdbc.queryForList(
                    fields + "where q.household_id=? and q.requested_by=? order by q.id desc limit 20 offset ?",
                    household.getId(), actor.id(), page * 20);
        }
        guard.authorizeManagement(actor, "Chỉ Ban quản trị được xét duyệt");
        return jdbc.queryForList(fields + "order by q.id desc limit 20 offset ?", page * 20);
    }

    @GetMapping("/mine")
    @Transactional
    public Map<String, Object> mine(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "") String requestType,
            @RequestParam(defaultValue = "0") int page) {
        if (page < 0 || page > 1000000) {
            throw invalid("Trang không hợp lệ");
        }
        if (!status.isEmpty() && !List.of("PENDING", "APPROVED", "REJECTED", "CANCELLED").contains(status)) {
            throw invalid("Trạng thái không hợp lệ");
        }
        if (!requestType.isEmpty() && !List.of("ADD_RESIDENT", "UPDATE_RESIDENT").contains(requestType)) {
            throw invalid("Loại yêu cầu không hợp lệ");
        }
        var household = contacts.lockOwnHousehold(actor);
        String scope = " from residence_requests q where q.household_id=? and q.requested_by=?";
        var counts = new LinkedHashMap<String, Long>();
        for (String state : List.of("PENDING", "APPROVED", "REJECTED", "CANCELLED")) {
            counts.put(state, 0L);
        }
        for (var row : jdbc.queryForList("select status,count(*) amount" + scope + " group by status", household.getId(), actor.id())) {
            counts.put(String.valueOf(row.get("status")), ((Number) row.get("amount")).longValue());
        }
        String filters = " and (?='' or q.status=?) and (?='' or q.request_type=?)";
        Long total = jdbc.queryForObject(
                "select count(*)" + scope + filters,
                Long.class,
                household.getId(), actor.id(), status, status, requestType, requestType);
        String fields = "select cast(q.id as char) id,cast(q.resident_id as char) residentId,q.request_type requestType,coalesce((select r.full_name from residents r where r.id=q.resident_id),JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.data.fullName'))) residentName,q.request_data data,q.reason,q.status,q.review_note reviewNote,q.created_at createdAt,q.reviewed_at reviewedAt";
        var items = jdbc.queryForList(
                fields + scope + filters + " order by q.id desc limit 20 offset ?",
                household.getId(), actor.id(), status, status, requestType, requestType, page * 20);
        return Map.of(
                "items", items,
                "statistics", counts,
                "totalElements", total,
                "totalPages", (total + 19) / 20,
                "page", page,
                "size", 20);
    }

    @PutMapping("/{id}/review")
    @Transactional(rollbackFor = Exception.class)
    public Map<String, String> review(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable Long id,
            @Valid @RequestBody Decision decision) throws Exception {
        guard.authorizeManagement(actor, "Chỉ Ban quản trị được xét duyệt");
        var found = jdbc.queryForList("select * from residence_requests where id=? for update", id);
        if (found.isEmpty()) {
            throw notFound();
        }
        var request = found.get(0);
        if (!"PENDING".equals(request.get("status"))) {
            throw conflict("Yêu cầu đã được xử lý");
        }
        String note = decision.note() == null ? null : decision.note().strip();
        if (!decision.approved() && (note == null || note.isBlank())) {
            throw invalid("Vui lòng nhập lý do từ chối");
        }
        if (decision.approved()) {
            long householdId = ((Number) request.get("household_id")).longValue();
            long requestedBy = ((Number) request.get("requested_by")).longValue();
            var household = households.findByIdForUpdate(householdId).orElseThrow(ResidenceRequestController::notFound);
            if (!household.isResiding() || household.getUser() == null || !household.getUser().getId().equals(requestedBy)) {
                throw conflict("Hộ hoặc chủ hộ đã thay đổi; cần gửi yêu cầu mới");
            }
            String reasonText = String.valueOf(request.get("reason"));
            if ("ADD_RESIDENT".equals(request.get("request_type"))) {
                var addition = mapper.readValue(String.valueOf(request.get("request_data")), Addition.class);
                validateAddition(addition.data());
                validateStartDate(addition, household.getMoveInDate());
                var data = addition.data();
                Resident created = residentService.createReviewed(actor, new CreateResidentRequest(
                        household.getId(),
                        data.fullName(),
                        data.birthDate(),
                        data.gender(),
                        data.relationship(),
                        addition.phone(),
                        data.identityNumber(),
                        addition.note()));
                jdbc.update("update residence_requests set resident_id=? where id=?", created.getId(), id);
                events.record(
                        created.getId(),
                        household.getId(),
                        household.getApartment().getId(),
                        "MOVE_IN",
                        addition.startDate(),
                        reasonText,
                        null,
                        events.residentSnapshot(created),
                        actor.id());
            } else {
                long residentId = ((Number) request.get("resident_id")).longValue();
                var member = residents.findByIdForUpdate(residentId).orElseThrow(ResidenceRequestController::notFound);
                if (!member.getHousehold().getId().equals(household.getId()) || !member.isActive()) {
                    throw conflict("Thành viên không còn thuộc hộ");
                }
                var before = mapper.readValue(String.valueOf(request.get("before_snapshot")), Details.class);
                if (!Details.from(member).equals(before)) {
                    throw conflict("Thông tin đã thay đổi sau khi gửi; cần gửi yêu cầu mới");
                }
                var data = mapper.readValue(String.valueOf(request.get("request_data")), Details.class);
                Map<String, Object> beforeEventSnapshot = events.residentSnapshot(member);
                Resident updated = residentService.updateReviewed(actor, member.getId(), new UpdateResidentRequest(
                        data.fullName(),
                        data.birthDate(),
                        data.gender(),
                        data.relationship(),
                        member.getPhone(),
                        data.identityNumber(),
                        member.getNote()));
                events.record(
                        updated.getId(),
                        household.getId(),
                        household.getApartment().getId(),
                        "UPDATE",
                        LocalDate.now(ResidentValidator.VIETNAM_ZONE),
                        reasonText,
                        beforeEventSnapshot,
                        events.residentSnapshot(updated),
                        actor.id());
            }
        }
        String status = decision.approved() ? "APPROVED" : "REJECTED";
        jdbc.update(
                "update residence_requests set status=?,reviewed_by=?,review_note=?,reviewed_at=UTC_TIMESTAMP(6) where id=?",
                status, actor.id(), note, id);
        return Map.of("status", status);
    }

    @PutMapping("/{id}/cancel")
    @Transactional
    public Map<String, String> cancel(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id) {
        var household = contacts.lockOwnHousehold(actor);
        int changed = jdbc.update(
                "update residence_requests set status='CANCELLED' where id=? and household_id=? and requested_by=? and status='PENDING'",
                id, household.getId(), actor.id());
        if (changed != 1) {
            throw conflict("Không thể hủy yêu cầu này");
        }
        return Map.of("status", "CANCELLED");
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "REQUEST_NOT_FOUND", "Không tìm thấy yêu cầu hoặc thành viên", Map.of());
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message, Map.of());
    }

    private static BusinessException conflict(String message) {
        return new BusinessException(HttpStatus.CONFLICT, "REQUEST_CONFLICT", message, Map.of());
    }
}
