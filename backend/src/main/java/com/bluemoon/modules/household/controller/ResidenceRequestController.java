package com.bluemoon.modules.household.controller;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.dto.ChangeRepresentativeRequest;
import com.bluemoon.modules.household.dto.CreateHouseholdRequest;
import com.bluemoon.modules.household.dto.CreateRegistrationRequest;
import com.bluemoon.modules.household.dto.MoveOutHouseholdRequest;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.entity.RegistrationType;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.household.repository.ResidenceRegistrationRepository;
import com.bluemoon.modules.household.service.HouseholdContactService;
import com.bluemoon.modules.household.service.HouseholdService;
import com.bluemoon.modules.household.service.ResidenceEventService;
import com.bluemoon.modules.household.service.ResidenceRegistrationService;
import com.bluemoon.modules.resident.dto.CreateResidentRequest;
import com.bluemoon.modules.resident.dto.MoveOutResidentRequest;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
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
    private static final Set<String> VALID_STATUSES = Set.of("PENDING", "APPROVED", "REJECTED", "CANCELLED");
    private static final Set<String> VALID_REQUEST_TYPES = Set.of(
            "REGISTER_VEHICLE",
            "STOP_VEHICLE",
            "ADD_RESIDENT",
            "UPDATE_RESIDENT",
            "REMOVE_RESIDENT",
            "CHANGE_REPRESENTATIVE",
            "PERMANENT_RESIDENCE",
            "TEMPORARY_RESIDENCE",
            "TEMPORARY_ABSENCE",
            "MOVE_OUT_HOUSEHOLD");

    private final com.bluemoon.modules.vehicle.service.VehicleRequestWorkflow vehicleRequests;
    private final JdbcTemplate jdbc;
    private final HouseholdContactService contacts;
    private final HouseholdRepository households;
    private final HouseholdService householdService;
    private final ResidentRepository residents;
    private final ResidentService residentService;
    private final ResidentValidator residentValidator;
    private final ResidenceRegistrationRepository registrations;
    private final ResidenceRegistrationService registrationService;
    private final ResidenceEventService events;
    private final AdminWriteGuard guard;
    private final ObjectMapper mapper;

    public ResidenceRequestController(
            JdbcTemplate jdbc,
            HouseholdContactService contacts,
            HouseholdRepository households,
            HouseholdService householdService,
            ResidentRepository residents,
            ResidentService residentService,
            ResidentValidator residentValidator,
            ResidenceRegistrationRepository registrations,
            ResidenceRegistrationService registrationService,
            ResidenceEventService events,
            AdminWriteGuard guard,
            ObjectMapper mapper,
            com.bluemoon.modules.vehicle.service.VehicleRequestWorkflow vehicleRequests) {
        this.vehicleRequests = vehicleRequests;
        this.jdbc = jdbc;
        this.contacts = contacts;
        this.households = households;
        this.householdService = householdService;
        this.residents = residents;
        this.residentService = residentService;
        this.residentValidator = residentValidator;
        this.registrations = registrations;
        this.registrationService = registrationService;
        this.events = events;
        this.guard = guard;
        this.mapper = mapper;
    }

    public record Details(
            @NotBlank @Size(max = 120) String fullName,
            @NotNull @PastOrPresent LocalDate birthDate,
            @NotNull Gender gender,
            @NotBlank @Size(max = 60) String relationship,
            @NotBlank @Pattern(regexp = "[0-9]{12}") String identityNumber) {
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

    public record Decision(
            @NotNull Boolean approved,
            @Size(max = 500) String note,
            @Valid CreateHouseholdRequest.AccountInput account,
            LocalDate effectiveDate) {
        @JsonAnySetter
        public void reject(String field, Object value) {
            throw new IllegalArgumentException("Unsupported decision field: " + field);
        }

        @Override
        public String toString() { return "Decision[approved=" + approved + ", details=REDACTED]"; }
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

    public record RemoveMemberSubmission(
            @NotNull(message = "Vui lòng chọn thành viên") @Positive Long residentId,
            @NotNull(message = "Vui lòng nhập ngày hiệu lực rời hộ") LocalDate effectiveDate,
            @NotBlank(message = "Vui lòng nhập lý do rời hộ") @Size(max = 500) String reason) {
        public RemoveMemberSubmission {
            reason = QueryUtils.optional(reason);
        }

        @JsonAnySetter
        public void reject(String field, Object value) {
            throw new IllegalArgumentException("Unsupported remove-member request field: " + field);
        }

        @Override
        public String toString() { return "RemoveMemberSubmission[REDACTED]"; }
    }

    public record ChangeRepresentativeSubmission(
            @NotNull(message = "Vui lòng chọn thành viên làm chủ hộ mới") @Positive Long residentId,
            boolean previousHeadMoveOut,
            @Size(max = 60, message = "Quan hệ mới của chủ hộ cũ tối đa 60 ký tự") String previousHeadRelationship,
            @NotNull(message = "Vui lòng nhập ngày hiệu lực") LocalDate effectiveDate,
            @NotBlank(message = "Vui lòng nhập lý do đổi chủ hộ") @Size(max = 500) String reason) {
        public ChangeRepresentativeSubmission {
            previousHeadRelationship = QueryUtils.optional(previousHeadRelationship);
            reason = QueryUtils.optional(reason);
        }

        @JsonAnySetter
        public void reject(String field, Object value) {
            throw new IllegalArgumentException("Unsupported representative request field: " + field);
        }

        @Override
        public String toString() { return "ChangeRepresentativeSubmission[REDACTED]"; }
    }

    public record MoveOutHouseholdSubmission(
            @NotNull(message = "Vui lòng nhập ngày chuyển đi dự kiến") LocalDate moveOutDate,
            @NotBlank(message = "Vui lòng nhập lý do chuyển đi") @Size(max = 500) String reason) {
        public MoveOutHouseholdSubmission {
            reason = QueryUtils.optional(reason);
        }

        @JsonAnySetter
        public void reject(String field, Object value) {
            throw new IllegalArgumentException("Unsupported move-out household request field: " + field);
        }

        @Override
        public String toString() { return "MoveOutHouseholdSubmission[REDACTED]"; }
    }

    public record RegistrationSubmission(
            @NotNull(message = "Vui lòng chọn loại đăng ký") RegistrationType registrationType,
            @Positive Long residentId,
            @Valid CreateRegistrationRequest.TemporaryResidentInput newResident,
            @NotNull(message = "Vui lòng nhập ngày bắt đầu") LocalDate startDate,
            LocalDate endDate,
            @Size(max = 255, message = "Địa chỉ / nơi đến tối đa 255 ký tự") String addressOrDestination,
            @NotBlank(message = "Vui lòng nhập lý do đăng ký") @Size(max = 500) String reason) {
        public RegistrationSubmission {
            addressOrDestination = QueryUtils.optional(addressOrDestination);
            reason = QueryUtils.optional(reason);
        }

        @JsonAnySetter
        public void reject(String field, Object value) {
            throw new IllegalArgumentException("Unsupported registration request field: " + field);
        }

        @Override
        public String toString() { return "RegistrationSubmission[REDACTED]"; }
    }

    private record RemoveMemberData(Long residentId, String residentName, LocalDate effectiveDate, String reason) {}

    private record ChangeRepresentativeData(
            Long residentId,
            String candidateName,
            boolean previousHeadMoveOut,
            String previousHeadRelationship,
            LocalDate effectiveDate,
            String reason) {}

    private record ChangeRepresentativeBefore(Details candidate, Long previousHeadId) {}

    private record MoveOutHouseholdData(LocalDate moveOutDate, String reason) {}

    private record RegistrationData(
            RegistrationType registrationType,
            Long residentId,
            String residentName,
            CreateRegistrationRequest.TemporaryResidentInput newResident,
            LocalDate startDate,
            LocalDate endDate,
            String addressOrDestination,
            String reason) {}

    @PostMapping("/register-vehicle")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,String> registerVehicle(@AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody com.bluemoon.modules.vehicle.service.VehicleRequestWorkflow.Registration body) throws Exception {
        return vehicleRequests.register(actor, body);
    }

    @PostMapping("/stop-vehicle")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,String> stopVehicle(@AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody com.bluemoon.modules.vehicle.service.VehicleRequestWorkflow.Stop body) throws Exception {
        return vehicleRequests.stop(actor, body);
    }

    private String scopeSql(String scope) {
        if (scope == null || scope.isBlank()) return "";
        if (!"VEHICLE".equals(scope)) throw invalid("Phạm vi yêu cầu không hợp lệ");
        return " and q.request_type in ('REGISTER_VEHICLE','STOP_VEHICLE')";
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
                && residents.existsByIdentityNumber(body.data().identityNumber())) {
            throw conflict("Số CCCD/định danh đã được sử dụng bởi nhân khẩu trong hệ thống");
        }
        jdbc.update(
                "insert into residence_requests(household_id,resident_id,request_type,request_data,before_snapshot,reason,requested_by) values(?,null,'ADD_RESIDENT',?,'{}',?,?)",
                household.getId(),
                mapper.writeValueAsString(body),
                body.reason().strip(),
                actor.id());
        return Map.of("status", "PENDING");
    }

    @PostMapping("/remove-member")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, String> removeMember(
            @AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody RemoveMemberSubmission body) throws Exception {
        var household = contacts.lockOwnHousehold(actor);
        var member = lockOwnedActiveMember(household, body.residentId());
        if (member.isHead()) {
            throw invalid("Không thể báo rời hộ cho chủ hộ qua mục này; vui lòng dùng Đổi chủ hộ hoặc Cả hộ chuyển đi");
        }
        LocalDate today = LocalDate.now(ResidentValidator.VIETNAM_ZONE);
        if (body.effectiveDate().isAfter(today)) {
            throw invalid("Ngày hiệu lực rời hộ không được ở tương lai");
        }
        if (body.effectiveDate().isBefore(household.getMoveInDate())) {
            throw invalid("Ngày hiệu lực rời hộ không được trước ngày hộ chuyển vào");
        }
        var payload = new RemoveMemberData(member.getId(), member.getFullName(), body.effectiveDate(), body.reason());
        jdbc.update(
                "insert into residence_requests(household_id,resident_id,request_type,request_data,before_snapshot,reason,requested_by) values(?,?,'REMOVE_RESIDENT',?,?,?,?)",
                household.getId(),
                member.getId(),
                mapper.writeValueAsString(payload),
                mapper.writeValueAsString(Details.from(member)),
                body.reason(),
                actor.id());
        return Map.of("status", "PENDING");
    }

    @PostMapping("/change-representative")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, String> requestChangeRepresentative(
            @AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody ChangeRepresentativeSubmission body) throws Exception {
        var household = contacts.lockOwnHousehold(actor);
        var candidate = lockOwnedActiveMember(household, body.residentId());
        if (candidate.isHead()) {
            throw invalid("Thành viên được chọn đang là chủ hộ hiện tại");
        }
        if (!body.previousHeadMoveOut() && body.previousHeadRelationship() != null
                && ResidentValidator.isHeadRelationship(body.previousHeadRelationship())) {
            throw invalid("Quan hệ mới của chủ hộ cũ không thể là Chủ hộ");
        }
        LocalDate today = LocalDate.now(ResidentValidator.VIETNAM_ZONE);
        if (body.effectiveDate().isAfter(today)) {
            throw invalid("Ngày hiệu lực đổi chủ hộ không được ở tương lai");
        }
        if (body.effectiveDate().isBefore(household.getMoveInDate())) {
            throw invalid("Ngày hiệu lực đổi chủ hộ không được trước ngày hộ chuyển vào");
        }
        Resident previousHead = residents
                .findFirstByHouseholdIdAndRelationshipAndActiveTrueOrderByIdAsc(household.getId(), Resident.HEAD_RELATIONSHIP)
                .orElse(null);
        String normalizedOldRel = body.previousHeadMoveOut()
                ? null
                : (body.previousHeadRelationship() != null ? body.previousHeadRelationship() : "Thành viên");
        var payload = new ChangeRepresentativeData(
                candidate.getId(),
                candidate.getFullName(),
                body.previousHeadMoveOut(),
                normalizedOldRel,
                body.effectiveDate(),
                body.reason());
        var before = new ChangeRepresentativeBefore(
                Details.from(candidate),
                previousHead == null ? null : previousHead.getId());
        jdbc.update(
                "insert into residence_requests(household_id,resident_id,request_type,request_data,before_snapshot,reason,requested_by) values(?,?,'CHANGE_REPRESENTATIVE',?,?,?,?)",
                household.getId(),
                candidate.getId(),
                mapper.writeValueAsString(payload),
                mapper.writeValueAsString(before),
                body.reason(),
                actor.id());
        return Map.of("status", "PENDING");
    }

    @PostMapping("/move-out-household")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, String> requestMoveOutHousehold(
            @AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody MoveOutHouseholdSubmission body) throws Exception {
        var household = contacts.lockOwnHousehold(actor);
        if (body.moveOutDate().isBefore(household.getMoveInDate())) {
            throw invalid("Ngày chuyển đi dự kiến không được trước ngày hộ chuyển vào");
        }
        var payload = new MoveOutHouseholdData(body.moveOutDate(), body.reason());
        jdbc.update(
                "insert into residence_requests(household_id,resident_id,request_type,request_data,before_snapshot,reason,requested_by) values(?,null,'MOVE_OUT_HOUSEHOLD',?,?,?,?)",
                household.getId(),
                mapper.writeValueAsString(payload),
                mapper.writeValueAsString(Map.of(
                        "householdId", household.getId(),
                        "moveInDate", household.getMoveInDate())),
                body.reason(),
                actor.id());
        return Map.of("status", "PENDING");
    }

    @PostMapping("/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, String> requestRegistration(
            @AuthenticationPrincipal SessionUser actor,
            @Valid @RequestBody RegistrationSubmission body) throws Exception {
        var household = contacts.lockOwnHousehold(actor);
        if (body.registrationType() != RegistrationType.PERMANENT_RESIDENCE && body.endDate() == null) {
            throw invalid("Đăng ký tạm trú / tạm vắng bắt buộc có ngày kết thúc");
        }
        if (body.endDate() != null && body.endDate().isBefore(body.startDate())) {
            throw invalid("Ngày kết thúc không được nhỏ hơn ngày bắt đầu");
        }
        if (body.residentId() != null && body.newResident() != null) {
            throw invalid("Chỉ chọn nhân khẩu có sẵn hoặc nhập nhân khẩu tạm trú mới");
        }
        if (body.residentId() == null && body.newResident() == null) {
            throw invalid("Vui lòng chọn nhân khẩu hoặc nhập thông tin người tạm trú mới");
        }
        if (body.newResident() != null && body.registrationType() != RegistrationType.TEMPORARY_RESIDENCE) {
            throw invalid("Chỉ hỗ trợ tiếp nhận nhân khẩu mới khi đăng ký tạm trú");
        }

        Resident existingMember = null;
        String subjectName;
        if (body.residentId() != null) {
            existingMember = lockOwnedActiveMember(household, body.residentId());
            if (registrations.existsOverlappingActive(
                    existingMember.getId(),
                    body.registrationType(),
                    body.startDate(),
                    body.endDate(),
                    null)) {
                throw conflict("Nhân khẩu đã có đăng ký cùng loại đang hiệu lực trong khoảng thời gian này");
            }
            subjectName = existingMember.getFullName();
        } else {
            var guest = body.newResident();
            if (ResidentValidator.isHeadRelationship(guest.relationship())) {
                throw invalid("Nhân khẩu tạm trú mới không thể làm chủ hộ");
            }
            residentValidator.validateForActiveHousehold(
                    guest.birthDate(),
                    guest.gender(),
                    guest.relationship(),
                    false,
                    guest.identityNumber(),
                    null,
                    "newResident.");
            subjectName = guest.fullName();
        }

        var payload = new RegistrationData(
                body.registrationType(),
                existingMember == null ? null : existingMember.getId(),
                subjectName,
                body.newResident(),
                body.startDate(),
                body.endDate(),
                body.addressOrDestination(),
                body.reason());
        jdbc.update(
                "insert into residence_requests(household_id,resident_id,request_type,request_data,before_snapshot,reason,requested_by) values(?,?,?,?,?,?,?)",
                household.getId(),
                existingMember == null ? null : existingMember.getId(),
                body.registrationType().name(),
                mapper.writeValueAsString(payload),
                existingMember == null ? "{}" : mapper.writeValueAsString(Details.from(existingMember)),
                body.reason(),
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
        return lockOwnedActiveMember(household, id);
    }

    private Resident lockOwnedActiveMember(Household household, Long id) {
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
                && residents.existsByIdentityNumberAndIdNot(body.data().identityNumber(), member.getId())) {
            throw conflict("Số CCCD/định danh đã được sử dụng bởi nhân khẩu trong hệ thống");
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
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "") String requestType,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String scope,
            @RequestParam(defaultValue = "0") @Min(0) int page) {
        if (page < 0 || page > 1000000) {
            throw invalid("Trang không hợp lệ");
        }
        String normalizedStatus = normalizeFilter(status, VALID_STATUSES, "Trạng thái không hợp lệ");
        String normalizedType = normalizeFilter(requestType, VALID_REQUEST_TYPES, "Loại yêu cầu không hợp lệ");
        String pattern = QueryUtils.toLikePattern(q, 120, "q", "Từ khóa tìm kiếm tối đa 120 ký tự", false);
        String compactPlate = q.replaceAll("[\\s.\\-]", "");
        String platePattern = QueryUtils.toLikePattern(compactPlate.isEmpty() ? q : compactPlate, 120, "q", "Invalid search", false);

        String baseSql = """
                select cast(q.id as char) id,
                       cast(q.household_id as char) householdId,
                       a.code apartmentCode,
                       cast(q.resident_id as char) residentId,
                       q.request_type requestType,
                       coalesce(r.full_name,
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.data.fullName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.newResident.fullName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.residentName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.candidateName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.licensePlate')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.before_snapshot,'$.licensePlate')),
                                head.full_name,
                                hu.full_name) residentName,
                       coalesce(head.full_name, hu.full_name) headName,
                       q.request_data data,
                       q.before_snapshot beforeSnapshot,
                       q.reason,
                       q.status,
                       q.review_note reviewNote,
                       reqUser.full_name requestedByName,
                       revUser.full_name reviewedByName,
                       q.created_at createdAt,
                       q.reviewed_at reviewedAt
                from residence_requests q
                join households h on h.id = q.household_id
                join apartments a on a.id = h.apartment_id
                join users hu on hu.id = h.user_id
                join users reqUser on reqUser.id = q.requested_by
                left join users revUser on revUser.id = q.reviewed_by
                left join residents r on r.id = q.resident_id
                left join residents head on head.household_id = h.id and head.active = 1 and head.relationship = 'HEAD'
                """;
        StringBuilder where = new StringBuilder(" where 1=1" + scopeSql(scope));
        List<Object> params = new ArrayList<>();
        if (actor.role() == Role.RESIDENT) {
            var household = contacts.lockOwnHousehold(actor);
            where.append(" and q.household_id=? and q.requested_by=?");
            params.add(household.getId());
            params.add(actor.id());
        } else {
            guard.authorizeManagementRead(actor, "Chỉ Ban quản trị được xét duyệt");
        }
        if (normalizedStatus != null) {
            where.append(" and q.status=?");
            params.add(normalizedStatus);
        }
        if (normalizedType != null) {
            where.append(" and q.request_type=?");
            params.add(normalizedType);
        }
        if (pattern != null) {
            where.append(" ").append("""
                     and (lower(coalesce(a.code, '')) like ? escape '!'
                     or lower(coalesce(r.full_name,
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.data.fullName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.newResident.fullName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.residentName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.candidateName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.licensePlate')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.before_snapshot,'$.licensePlate')),
                                head.full_name,
                                hu.full_name)) like ? escape '!'
                     or lower(coalesce(JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.licensePlate')), JSON_UNQUOTE(JSON_EXTRACT(q.before_snapshot,'$.licensePlate')), '')) like ? escape '!'
                     or lower(coalesce(q.reason, '')) like ? escape '!'
                     or lower(coalesce(reqUser.full_name, '')) like ? escape '!')""");
            params.add(pattern);
            params.add(pattern);
            params.add(platePattern);
            params.add(pattern);
            params.add(pattern);
        }
        params.add(page * 20);
        return jdbc.queryForList(baseSql + where + " order by q.id desc limit 20 offset ?", params.toArray());
    }

    @GetMapping("/statistics")
    @Transactional(readOnly = true)
    public Map<String, Long> statistics(@AuthenticationPrincipal SessionUser actor, @RequestParam(defaultValue = "") String scope) {
        guard.authorizeManagementRead(actor, "Chỉ Ban quản trị được xem thống kê yêu cầu cư trú");
        var counts = new LinkedHashMap<String, Long>();
        for (String state : List.of("PENDING", "APPROVED", "REJECTED", "CANCELLED")) {
            counts.put(state, 0L);
        }
        for (var row : jdbc.queryForList("select q.status, count(*) amount from residence_requests q where 1=1" + scopeSql(scope) + " group by q.status")) {
            counts.put(String.valueOf(row.get("status")), ((Number) row.get("amount")).longValue());
        }
        return counts;
    }

    @GetMapping("/mine")
    @Transactional
    public Map<String, Object> mine(
            @AuthenticationPrincipal SessionUser actor,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "") String requestType,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String scope,
            @RequestParam(defaultValue = "0") int page) {
        if (page < 0 || page > 1000000) {
            throw invalid("Trang không hợp lệ");
        }
        String normalizedStatus = normalizeFilter(status, VALID_STATUSES, "Trạng thái không hợp lệ");
        String normalizedType = normalizeFilter(requestType, VALID_REQUEST_TYPES, "Loại yêu cầu không hợp lệ");
        String pattern = QueryUtils.toLikePattern(q, 120, "q", "Từ khóa tìm kiếm tối đa 120 ký tự", false);
        String compactPlate = q.replaceAll("[\\s.\\-]", "");
        String platePattern = QueryUtils.toLikePattern(compactPlate.isEmpty() ? q : compactPlate, 120, "q", "Invalid search", false);

        var household = contacts.lockOwnHousehold(actor);
        String baseScope = " from residence_requests q left join residents r on r.id=q.resident_id where q.household_id=? and q.requested_by=?" + scopeSql(scope);
        var counts = new LinkedHashMap<String, Long>();
        for (String state : List.of("PENDING", "APPROVED", "REJECTED", "CANCELLED")) {
            counts.put(state, 0L);
        }
        for (var row : jdbc.queryForList(
                "select q.status,count(*) amount from residence_requests q where q.household_id=? and q.requested_by=?" + scopeSql(scope) + " group by q.status",
                household.getId(), actor.id())) {
            counts.put(String.valueOf(row.get("status")), ((Number) row.get("amount")).longValue());
        }

        StringBuilder filterSql = new StringBuilder();
        List<Object> filterParams = new ArrayList<>();
        filterParams.add(household.getId());
        filterParams.add(actor.id());
        if (normalizedStatus != null) {
            filterSql.append(" and q.status=?");
            filterParams.add(normalizedStatus);
        }
        if (normalizedType != null) {
            filterSql.append(" and q.request_type=?");
            filterParams.add(normalizedType);
        }
        if (pattern != null) {
            filterSql.append("""
                     and (lower(coalesce(r.full_name,
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.data.fullName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.newResident.fullName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.residentName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.candidateName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.licensePlate')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.before_snapshot,'$.licensePlate')),
                                '')) like ? escape '!'
                     or lower(coalesce(JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.licensePlate')), JSON_UNQUOTE(JSON_EXTRACT(q.before_snapshot,'$.licensePlate')), '')) like ? escape '!'
                     or lower(coalesce(q.reason, '')) like ? escape '!')""");
            filterParams.add(pattern);
            filterParams.add(platePattern);
            filterParams.add(pattern);
        }

        Long total = jdbc.queryForObject(
                "select count(*)" + baseScope + filterSql,
                Long.class,
                filterParams.toArray());
        long totalCount = total == null ? 0L : total;

        String fields = """
                select cast(q.id as char) id,
                       cast(q.resident_id as char) residentId,
                       q.request_type requestType,
                       coalesce(r.full_name,
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.data.fullName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.newResident.fullName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.residentName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.candidateName')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.request_data,'$.licensePlate')),
                                JSON_UNQUOTE(JSON_EXTRACT(q.before_snapshot,'$.licensePlate'))) residentName,
                       q.request_data data,
                       q.before_snapshot beforeSnapshot,
                       q.reason,
                       q.status,
                       q.review_note reviewNote,
                       q.created_at createdAt,
                       q.reviewed_at reviewedAt""";
        List<Object> pageParams = new ArrayList<>(filterParams);
        pageParams.add(page * 20);
        var items = jdbc.queryForList(
                fields + baseScope + filterSql + " order by q.id desc limit 20 offset ?",
                pageParams.toArray());
        return Map.of(
                "items", items,
                "statistics", counts,
                "totalElements", totalCount,
                "totalPages", (totalCount + 19) / 20,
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
        if (Set.of("REGISTER_VEHICLE", "STOP_VEHICLE").contains(String.valueOf(request.get("request_type"))) && (note == null || note.isBlank())) {
            throw invalid("Vui lòng ghi nhận lý do xét duyệt phương tiện");
        }
        if (decision.approved()) {
            approveRequest(actor, id, request, decision);
        }
        String status = decision.approved() ? "APPROVED" : "REJECTED";
        jdbc.update(
                "update residence_requests set status=?,reviewed_by=?,review_note=?,reviewed_at=UTC_TIMESTAMP(6) where id=?",
                status, actor.id(), note, id);
        vehicleRequests.notifyResult(id, request, status, note);
        return Map.of("status", status);
    }

    private void approveRequest(
            SessionUser actor,
            Long id,
            Map<String, Object> request,
            Decision decision) throws Exception {
        long householdId = ((Number) request.get("household_id")).longValue();
        long requestedBy = ((Number) request.get("requested_by")).longValue();
        var household = households.findByIdForUpdate(householdId).orElseThrow(ResidenceRequestController::notFound);
        if (!household.isResiding() || household.getUser() == null || !household.getUser().getId().equals(requestedBy)) {
            throw conflict("Hộ hoặc chủ hộ đã thay đổi; cần gửi yêu cầu mới");
        }
        String requestType = String.valueOf(request.get("request_type"));
        String reasonText = String.valueOf(request.get("reason"));
        String rawData = String.valueOf(request.get("request_data"));
        String rawBefore = String.valueOf(request.get("before_snapshot"));

        switch (requestType) {
            case "REGISTER_VEHICLE", "STOP_VEHICLE" -> vehicleRequests.approve(actor, household, request);
            case "ADD_RESIDENT" -> {
                var addition = mapper.readValue(rawData, Addition.class);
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
            }
            case "UPDATE_RESIDENT" -> {
                var member = lockExpectedActiveMember(household, request, rawBefore);
                var data = mapper.readValue(rawData, Details.class);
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
            case "REMOVE_RESIDENT" -> {
                var member = lockExpectedActiveMember(household, request, rawBefore);
                var payload = mapper.readValue(rawData, RemoveMemberData.class);
                LocalDate effectiveDate = decision.effectiveDate() != null
                        ? decision.effectiveDate()
                        : payload.effectiveDate();
                residentService.moveOutReviewed(actor, member.getId(), new MoveOutResidentRequest(effectiveDate, reasonText));
            }
            case "CHANGE_REPRESENTATIVE" -> {
                if (decision.account() == null) {
                    throw QueryUtils.invalid("account", "Vui lòng cấp tài khoản đăng nhập cho chủ hộ mới khi duyệt đổi chủ hộ");
                }
                var payload = mapper.readValue(rawData, ChangeRepresentativeData.class);
                var before = mapper.readValue(rawBefore, ChangeRepresentativeBefore.class);
                long candidateId = ((Number) request.get("resident_id")).longValue();
                var candidate = residents.findByIdForUpdate(candidateId).orElseThrow(ResidenceRequestController::notFound);
                if (!candidate.getHousehold().getId().equals(household.getId()) || !candidate.isActive()) {
                    throw conflict("Thành viên được chọn không còn thuộc hộ");
                }
                if (before.candidate() != null && !Details.from(candidate).equals(before.candidate())) {
                    throw conflict("Thông tin thành viên được chọn đã thay đổi sau khi gửi; cần gửi yêu cầu mới");
                }
                Resident currentHead = residents
                        .findFirstByHouseholdIdAndRelationshipAndActiveTrueOrderByIdAsc(household.getId(), Resident.HEAD_RELATIONSHIP)
                        .orElse(null);
                Long currentHeadId = currentHead == null ? null : currentHead.getId();
                if (!java.util.Objects.equals(currentHeadId, before.previousHeadId())) {
                    throw conflict("Chủ hộ hiện tại đã thay đổi sau khi gửi; cần gửi yêu cầu mới");
                }
                LocalDate effectiveDate = decision.effectiveDate() != null
                        ? decision.effectiveDate()
                        : payload.effectiveDate();
                householdService.changeRepresentative(actor, household.getId(), new ChangeRepresentativeRequest(
                        candidate.getId(),
                        decision.account(),
                        payload.previousHeadMoveOut(),
                        payload.previousHeadRelationship(),
                        effectiveDate,
                        reasonText));
            }
            case "MOVE_OUT_HOUSEHOLD" -> {
                var payload = mapper.readValue(rawData, MoveOutHouseholdData.class);
                LocalDate confirmedDate = decision.effectiveDate() != null
                        ? decision.effectiveDate()
                        : payload.moveOutDate();
                householdService.moveOut(actor, household.getId(), new MoveOutHouseholdRequest(confirmedDate, reasonText));
            }
            case "PERMANENT_RESIDENCE", "TEMPORARY_RESIDENCE", "TEMPORARY_ABSENCE" -> {
                var payload = mapper.readValue(rawData, RegistrationData.class);
                RegistrationType regType = RegistrationType.valueOf(requestType);
                Long targetResidentId = payload.residentId();
                if (targetResidentId != null) {
                    var member = lockExpectedActiveMember(household, request, rawBefore);
                    targetResidentId = member.getId();
                }
                var createdReg = registrationService.createReviewed(actor, new CreateRegistrationRequest(
                        household.getId(),
                        targetResidentId,
                        payload.newResident(),
                        regType,
                        payload.startDate(),
                        payload.endDate(),
                        payload.addressOrDestination(),
                        reasonText));
                if (targetResidentId == null && createdReg.residentId() != null) {
                    jdbc.update("update residence_requests set resident_id=? where id=?",
                            Long.valueOf(createdReg.residentId()), id);
                }
            }
            default -> throw invalid("Loại yêu cầu chưa được hỗ trợ duyệt: " + requestType);
        }
    }

    private Resident lockExpectedActiveMember(Household household, Map<String, Object> request, String rawBefore)
            throws Exception {
        long residentId = ((Number) request.get("resident_id")).longValue();
        var member = residents.findByIdForUpdate(residentId).orElseThrow(ResidenceRequestController::notFound);
        if (!member.getHousehold().getId().equals(household.getId()) || !member.isActive()) {
            throw conflict("Thành viên không còn thuộc hộ");
        }
        var before = mapper.readValue(rawBefore, Details.class);
        if (!Details.from(member).equals(before)) {
            throw conflict("Thông tin đã thay đổi sau khi gửi; cần gửi yêu cầu mới");
        }
        return member;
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

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> constraint(DataIntegrityViolationException error) {
        String message = String.valueOf(error.getMostSpecificCause().getMessage());
        if (message.contains("uk_residents_identity_number") || message.contains("uk_residents_active_identity_number")) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "RESIDENT_IDENTITY_NUMBER_TAKEN",
                    "Số CCCD/định danh đã tồn tại trong hệ thống",
                    Map.of("identityNumber", "Số CCCD/định danh đã tồn tại"),
                    Map.of(),
                    Instant.now()));
        }
        if (message.contains("uq_parking_active_plate")) {
            return ResponseEntity.status(409).body(ApiErrorResponse.of("VEHICLE_PLATE_ACTIVE", "Biển số đang được đăng ký gửi xe"));
        }
        if (message.contains("uk_users_username")) {
            return ResponseEntity.status(409).body(new ApiErrorResponse(
                    "USERNAME_TAKEN",
                    "Tên đăng nhập đã được sử dụng",
                    Map.of("account.username", "Tên đăng nhập đã được sử dụng"),
                    Map.of(),
                    Instant.now()));
        }
        return ResponseEntity.status(409).body(ApiErrorResponse.of("DATA_CONFLICT", "Dữ liệu không thỏa điều kiện lưu"));
    }

    private static String normalizeFilter(String value, Set<String> allowed, String errorMessage) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.strip().toUpperCase(Locale.ROOT);
        if (!allowed.contains(normalized)) {
            throw invalid(errorMessage);
        }
        return normalized;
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
