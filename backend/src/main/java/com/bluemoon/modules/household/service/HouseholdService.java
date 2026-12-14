package com.bluemoon.modules.household.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.household.dto.ApartmentCandidateResponse;
import com.bluemoon.modules.household.dto.ChangeRepresentativeRequest;
import com.bluemoon.modules.household.dto.CreateHouseholdRequest;
import com.bluemoon.modules.household.dto.CreateRegistrationRequest;
import com.bluemoon.modules.household.dto.HouseholdDetailResponse;
import com.bluemoon.modules.household.dto.HouseholdResponse;
import com.bluemoon.modules.household.dto.MoveOutHouseholdRequest;
import com.bluemoon.modules.household.dto.ResidenceEventResponse;
import com.bluemoon.modules.household.dto.UpdateHouseholdRequest;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.resident.dto.ResidentResponse;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.resident.service.ResidentValidator;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HouseholdService {
    private static final Set<String> SORT_FIELDS = Set.of("moveInDate", "moveOutDate", "createdAt", "updatedAt");

    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final ApartmentRepository apartments;
    private final ResidentValidator residentValidator;
    private final AdminWriteGuard adminGuard;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final ResidenceEventService events;
    private final ResidenceRegistrationService registrations;
    private final com.bluemoon.modules.vehicle.service.VehicleHouseholdLifecycle vehicleLifecycle;

    public HouseholdService(
            HouseholdRepository households,
            ResidentRepository residents,
            ApartmentRepository apartments,
            ResidentValidator residentValidator,
            AdminWriteGuard adminGuard,
            UserRepository users,
            PasswordEncoder encoder,
            ResidenceEventService events,
            ResidenceRegistrationService registrations,
            com.bluemoon.modules.vehicle.service.VehicleHouseholdLifecycle vehicleLifecycle) {
        this.households = households;
        this.residents = residents;
        this.apartments = apartments;
        this.residentValidator = residentValidator;
        this.adminGuard = adminGuard;
        this.users = users;
        this.encoder = encoder;
        this.events = events;
        this.registrations = registrations;
        this.vehicleLifecycle = vehicleLifecycle;
    }

    @Transactional(readOnly = true)
    public PageResponse<HouseholdResponse> list(
            SessionUser actor,
            String q,
            String statusFilter,
            Long apartmentId,
            int page,
            int size,
            String sort) {
        String pattern = QueryUtils.toLikePattern(q, 120, "q", "Từ khóa tìm kiếm tối đa 120 ký tự", false);
        Boolean residing = parseResidingFilter(statusFilter);
        var pageable = QueryUtils.pageRequest(page, size, sort, SORT_FIELDS);
        var resultPage = households.search(pattern, residing, apartmentId, pageable);
        var ids = resultPage.getContent().stream().map(Household::getId).toList();
        Map<Long, List<Resident>> membersByHousehold = ids.isEmpty()
                ? Map.of()
                : residents.findByHouseholdIdInOrderByIdAsc(ids).stream()
                        .collect(Collectors.groupingBy(r -> r.getHousehold().getId()));
        return PageResponse.from(resultPage.map(h -> {
            List<Resident> members = membersByHousehold.getOrDefault(h.getId(), List.of());
            Resident head = resolveHead(h, members);
            int memberCount = h.isResiding()
                    ? (int) members.stream().filter(Resident::isActive).count()
                    : members.size();
            return HouseholdResponse.from(h, head, memberCount);
        }));
    }

    @Transactional(readOnly = true)
    public HouseholdDetailResponse detail(SessionUser actor, Long id) {
        Household household = households.findByIdWithDetails(id).orElseThrow(HouseholdService::notFound);
        List<Resident> members = residents.findByHouseholdIdOrderByActiveDescIdAsc(household.getId());
        Resident head = resolveHead(household, members);
        return HouseholdDetailResponse.from(household, head, members.stream().map(ResidentResponse::from).toList());
    }

    @Transactional(readOnly = true)
    public List<ResidenceEventResponse> events(SessionUser actor, Long id) {
        if (!households.existsById(id)) {
            throw notFound();
        }
        return events.listByHousehold(id);
    }

    @Transactional(readOnly = true)
    public PageResponse<ApartmentCandidateResponse> apartmentCandidates(String q, int page) {
        if (page < 0) {
            throw QueryUtils.invalid("page", "Trang phải từ 0");
        }
        String pattern = QueryUtils.toLikePattern(q, 32, "q", "Tìm kiếm mã căn tối đa 32 ký tự", true);
        var pageable = PageRequest.of(page, 20, Sort.by("code").and(Sort.by("id")));
        return PageResponse.from(apartments.searchVacant(pattern, pageable).map(ApartmentCandidateResponse::from));
    }

    /** Advisory checks only; create rechecks under the apartment lock before writing. */
    @Transactional
    public void validateIntakeStep(SessionUser actor, CreateHouseholdRequest body, int step) {
        adminGuard.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được tiếp nhận hộ gia đình");
        Map<String, String> errors = new LinkedHashMap<>();
        if (body.apartmentId() == null || !apartments.existsById(body.apartmentId())) {
            errors.put("apartmentId", "Không tìm thấy căn hộ");
        } else if (households.existsActiveByApartmentId(body.apartmentId())) {
            errors.put("apartmentId", "Căn hộ đã có hộ gia đình đang cư trú");
        }
        if (step >= 1) {
            if (users.existsByUsername(body.account().username())) {
                errors.put("account.username", "Tên đăng nhập đã được sử dụng");
            }
            if (body.account().password().getBytes(StandardCharsets.UTF_8).length > 72) {
                errors.put("account.password", "Mật khẩu tối đa 72 byte UTF-8");
            }
            checkIntakeIdentity(body.representative().identityNumber(), "representative.identityNumber", errors);
        }
        if (step >= 2) {
            var identities = new java.util.HashSet<String>();
            identities.add(body.representative().identityNumber());
            for (int i = 0; i < body.members().size(); i++) {
                var member = body.members().get(i);
                String prefix = "members[" + i + "].";
                checkIntakeIdentity(member.identityNumber(), prefix + "identityNumber", errors);
                if (!identities.add(member.identityNumber())) {
                    errors.put(prefix + "identityNumber", "Số định danh trùng trong danh sách tiếp nhận");
                }
                if (ResidentValidator.isHeadRelationship(member.relationship())) {
                    errors.put(prefix + "relationship", "Không thể thêm chủ hộ thứ hai");
                }
            }
        }
        if (!errors.isEmpty()) {
            throw new BusinessException(HttpStatus.CONFLICT, "INTAKE_VALIDATION_ERROR",
                    "Vui lòng sửa thông tin được đánh dấu trước khi tiếp tục", errors);
        }
    }

    private void checkIntakeIdentity(String identity, String field, Map<String, String> errors) {
        if (residents.existsByIdentityNumber(identity)) {
            errors.put(field, "Số định danh đã tồn tại trong hệ thống; cần xử lý tái tiếp nhận hoặc chuyển hộ để giữ lịch sử");
        }
    }

    @Transactional
    public HouseholdDetailResponse create(SessionUser actor, CreateHouseholdRequest body) {
        adminGuard.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được tiếp nhận hộ gia đình");
        if (body.moveInDate() == null) {
            throw QueryUtils.invalid("moveInDate", "Vui lòng nhập ngày chuyển vào");
        }
        if (body.representative() == null) {
            throw QueryUtils.invalid("representative", "Vui lòng nhập thông tin người đại diện");
        }
        if (body.account() == null) {
            throw QueryUtils.invalid("account", "Vui lòng nhập tài khoản chủ hộ");
        }

        Apartment apartment = apartments.findLockedById(body.apartmentId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "APARTMENT_NOT_FOUND",
                        "Không tìm thấy căn hộ", Map.of("apartmentId", "Không tìm thấy căn hộ")));
        if (households.existsActiveByApartmentId(apartment.getId())) {
            throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_APARTMENT_OCCUPIED",
                    "Căn hộ đã có hộ gia đình đang cư trú",
                    Map.of("apartmentId", "Căn hộ đã có hộ gia đình đang cư trú"));
        }

        var repInput = body.representative();
        residentValidator.validateForActiveHousehold(
                repInput.birthDate(),
                repInput.gender(),
                Resident.HEAD_RELATIONSHIP,
                true,
                repInput.identityNumber(),
                null,
                "representative.");

        var identities = new java.util.HashSet<String>();
        identities.add(repInput.identityNumber());
        for (int i = 0; i < body.members().size(); i++) {
            var member = body.members().get(i);
            String prefix = "members[" + i + "].";
            residentValidator.validateForActiveHousehold(member.birthDate(), member.gender(),
                    member.relationship(), false, member.identityNumber(), null, prefix);
            if (!identities.add(member.identityNumber())) {
                throw QueryUtils.invalid(prefix + "identityNumber", "Số định danh trùng trong danh sách tiếp nhận");
            }
        }

        UserAccount account = createResidentAccount(body.account(), repInput.fullName());

        Household household = new Household(apartment, account, body.moveInDate(), body.note());
        households.saveAndFlush(household);

        Resident representative = new Resident(
                household,
                repInput.fullName(),
                repInput.birthDate(),
                repInput.gender(),
                Resident.HEAD_RELATIONSHIP,
                repInput.phone(),
                repInput.identityNumber(),
                repInput.note());
        residents.saveAndFlush(representative);

        events.record(
                representative.getId(),
                household.getId(),
                apartment.getId(),
                "MOVE_IN",
                body.moveInDate(),
                "Tiếp nhận hộ gia đình mới",
                null,
                intakeSnapshot(household, representative),
                actor.id());

        registrations.create(actor, new CreateRegistrationRequest(
                household.getId(),
                representative.getId(),
                null,
                body.registrationType(),
                body.moveInDate(),
                body.registrationEndDate(),
                null,
                "Đăng ký cư trú khi tiếp nhận hộ gia đình"));

        var accepted = new java.util.ArrayList<ResidentResponse>();
        accepted.add(ResidentResponse.from(representative));
        for (var input : body.members()) {
            Resident member = residents.saveAndFlush(new Resident(household, input.fullName(),
                    input.birthDate(), input.gender(), input.relationship(), input.phone(), input.identityNumber(), null));
            events.record(member.getId(), household.getId(), apartment.getId(), "MOVE_IN", body.moveInDate(),
                    "Tiếp nhận thành viên cùng hộ gia đình", null, intakeSnapshot(household, member), actor.id());
            accepted.add(ResidentResponse.from(member));
        }
        return HouseholdDetailResponse.from(household, representative, accepted);
    }

    @Transactional
    public HouseholdDetailResponse update(SessionUser actor, Long id, UpdateHouseholdRequest body) {
        adminGuard.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được cập nhật hộ gia đình");
        if (body.moveInDate() == null) {
            throw QueryUtils.invalid("moveInDate", "Vui lòng nhập ngày chuyển vào");
        }
        Household household = households.findByIdForUpdate(id).orElseThrow(HouseholdService::notFound);
        if (!household.isResiding()) {
            throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_MOVED_OUT",
                    "Hộ gia đình đã chuyển đi, không thể chỉnh sửa", Map.of());
        }
        List<Resident> members = residents.findByHouseholdIdOrderByActiveDescIdAsc(household.getId());
        Resident head = resolveHead(household, members);
        Map<String, Object> beforeSnapshot = householdSnapshot(household, head, members);

        household.updateDetails(body.moveInDate(), body.note());
        households.saveAndFlush(household);

        events.record(
                null,
                household.getId(),
                household.getApartment().getId(),
                "UPDATE",
                LocalDate.now(ResidentValidator.VIETNAM_ZONE),
                "Cập nhật thông tin hộ gia đình",
                beforeSnapshot,
                householdSnapshot(household, head, members),
                actor.id());

        return HouseholdDetailResponse.from(household, head, members.stream().map(ResidentResponse::from).toList());
    }

    @Transactional
    public HouseholdDetailResponse changeRepresentative(SessionUser actor, Long id, ChangeRepresentativeRequest body) {
        adminGuard.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được đổi chủ hộ");
        Household household = households.findByIdForUpdate(id).orElseThrow(HouseholdService::notFound);
        if (!household.isResiding()) {
            throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_MOVED_OUT",
                    "Hộ gia đình đã chuyển đi, không thể đổi chủ hộ", Map.of());
        }
        Resident nextRep = residents.findByIdForUpdate(body.residentId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "RESIDENT_NOT_FOUND",
                        "Không tìm thấy nhân khẩu", Map.of("residentId", "Không tìm thấy nhân khẩu")));
        if (!nextRep.getHousehold().getId().equals(household.getId())) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "REPRESENTATIVE_NOT_IN_HOUSEHOLD",
                    "Chủ hộ mới phải là thành viên thuộc hộ gia đình này",
                    Map.of("residentId", "Chủ hộ mới phải là thành viên thuộc hộ gia đình này"));
        }
        if (!nextRep.isActive()) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "REPRESENTATIVE_MOVED_OUT",
                    "Nhân khẩu đã chuyển đi không thể làm chủ hộ",
                    Map.of("residentId", "Nhân khẩu đã chuyển đi không thể làm chủ hộ"));
        }

        Resident previousHead = residents
                .findFirstByHouseholdIdAndRelationshipAndActiveTrueOrderByIdAsc(household.getId(), Resident.HEAD_RELATIONSHIP)
                .orElse(null);
        if (previousHead != null && previousHead.getId().equals(nextRep.getId())) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "SAME_REPRESENTATIVE",
                    "Thành viên này đang là chủ hộ hiện tại",
                    Map.of("residentId", "Vui lòng chọn thành viên khác làm chủ hộ mới"));
        }

        LocalDate today = LocalDate.now(ResidentValidator.VIETNAM_ZONE);
        LocalDate effectiveDate = body.effectiveDate() != null ? body.effectiveDate() : today;
        if (effectiveDate.isAfter(today)) {
            throw QueryUtils.invalid("effectiveDate", "Ngày hiệu lực không được sau ngày hiện tại");
        }
        if (effectiveDate.isBefore(household.getMoveInDate())) {
            throw QueryUtils.invalid("effectiveDate", "Ngày hiệu lực không được trước ngày hộ chuyển vào");
        }

        String nextOldRelationship = null;
        if (!body.previousHeadMoveOut()) {
            if (body.previousHeadRelationship() != null && ResidentValidator.isHeadRelationship(body.previousHeadRelationship())) {
                throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "MULTIPLE_HEAD_NOT_ALLOWED",
                        "Quan hệ mới của chủ hộ cũ không thể là Chủ hộ",
                        Map.of("previousHeadRelationship", "Quan hệ mới của chủ hộ cũ không thể là Chủ hộ"));
            }
            nextOldRelationship = body.previousHeadRelationship() != null ? body.previousHeadRelationship() : "Thành viên";
        }

        if (body.account() == null) {
            throw QueryUtils.invalid("account", "Cần cấp tài khoản riêng cho chủ hộ mới");
        }
        UserAccount oldAccount = users.findLockedById(household.getUser().getId()).orElseThrow();
        Map<String, Object> beforeChangeSnapshot = representativeSnapshot(
                oldAccount, previousHead, nextRep.getRelationship());

        // Revoke the old head account and link the newly issued account before updating HEAD flags.
        oldAccount.changeActive(false);
        users.saveAndFlush(oldAccount);

        UserAccount newAccount = createResidentAccount(body.account(), nextRep.getFullName());
        household.assignUser(newAccount);
        households.saveAndFlush(household);

        // Clear the old active HEAD marker before promoting nextRep so uk_residents_active_head holds per statement.
        if (previousHead != null) {
            Map<String, Object> prevHeadBefore = events.residentSnapshot(previousHead);
            if (body.previousHeadMoveOut()) {
                UserAccount manager = users.findLockedById(actor.id()).orElseThrow();
                previousHead.deactivate(body.reason());
                residents.saveAndFlush(previousHead);
                registrations.closeActiveTempRegistrationsForResident(
                        previousHead, effectiveDate, body.reason(), manager);
                events.record(
                        previousHead.getId(),
                        household.getId(),
                        household.getApartment().getId(),
                        "MOVE_OUT",
                        effectiveDate,
                        body.reason(),
                        prevHeadBefore,
                        events.residentSnapshot(previousHead),
                        actor.id());
            } else {
                previousHead.assignRelationship(nextOldRelationship);
                residents.saveAndFlush(previousHead);
            }
        }

        nextRep.assignRelationship(Resident.HEAD_RELATIONSHIP);
        residents.saveAndFlush(nextRep);

        Map<String, Object> afterChangeSnapshot = representativeSnapshot(
                newAccount, nextRep, previousHead == null ? null : previousHead.getRelationship());
        afterChangeSnapshot.put("previousHeadId", previousHead == null ? null : previousHead.getId());
        afterChangeSnapshot.put("previousHeadMoveOut", body.previousHeadMoveOut());
        afterChangeSnapshot.put("previousHeadActive", previousHead != null && previousHead.isActive());

        events.record(
                nextRep.getId(),
                household.getId(),
                household.getApartment().getId(),
                "CHANGE_REPRESENTATIVE",
                effectiveDate,
                body.reason(),
                beforeChangeSnapshot,
                afterChangeSnapshot,
                actor.id());

        List<Resident> members = residents.findByHouseholdIdOrderByActiveDescIdAsc(household.getId());
        return HouseholdDetailResponse.from(household, nextRep, members.stream().map(ResidentResponse::from).toList());
    }

    @Transactional
    public HouseholdDetailResponse moveOut(SessionUser actor, Long id, MoveOutHouseholdRequest body) {
        adminGuard.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được xác nhận hộ chuyển đi");
        if (body.moveOutDate() == null) {
            throw QueryUtils.invalid("moveOutDate", "Vui lòng nhập ngày chuyển đi");
        }
        Household household = households.findByIdForUpdate(id).orElseThrow(HouseholdService::notFound);
        if (!household.isResiding()) {
            throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_MOVED_OUT",
                    "Hộ gia đình này đã được ghi nhận chuyển đi trước đó", Map.of());
        }
        LocalDate today = LocalDate.now(ResidentValidator.VIETNAM_ZONE);
        if (body.moveOutDate().isAfter(today)) {
            throw QueryUtils.invalid("moveOutDate", "Ngày chuyển đi thực tế không được ở tương lai");
        }
        if (body.moveOutDate().isBefore(household.getMoveInDate())) {
            throw QueryUtils.invalid("moveOutDate", "Ngày chuyển đi không được trước ngày chuyển vào");
        }

        List<Resident> allMembers = residents.findByHouseholdIdOrderByActiveDescIdAsc(household.getId());
        Resident head = resolveHead(household, allMembers);
        Map<String, Object> beforeSnapshot = householdSnapshot(household, head, allMembers);

        vehicleLifecycle.endParking(household.getId(), body.moveOutDate());
        household.markMovedOut(body.moveOutDate());
        households.saveAndFlush(household);

        for (Resident member : allMembers) {
            if (member.isActive()) {
                member.deactivate(null);
                residents.saveAndFlush(member);
            }
        }

        UserAccount manager = users.findLockedById(actor.id()).orElseThrow();
        registrations.closeActiveTempRegistrationsForHousehold(
                household, body.moveOutDate(), body.reason(), manager);

        UserAccount account = users.findLockedById(household.getUser().getId()).orElseThrow();
        account.changeActive(false);
        users.saveAndFlush(account);

        events.record(
                null,
                household.getId(),
                household.getApartment().getId(),
                "MOVE_OUT",
                body.moveOutDate(),
                body.reason(),
                beforeSnapshot,
                householdSnapshot(household, head, allMembers),
                actor.id());

        return HouseholdDetailResponse.from(household, head, allMembers.stream().map(ResidentResponse::from).toList());
    }

    private UserAccount createResidentAccount(CreateHouseholdRequest.AccountInput input, String fullName) {
        if (input.password() == null || input.password().isBlank() || input.password().length() < 6) {
            throw QueryUtils.invalid("account.password", "Mật khẩu cần ít nhất 6 ký tự và tối đa 72 byte UTF-8");
        }
        if (input.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw QueryUtils.invalid("account.password", "Mật khẩu tối đa 72 byte UTF-8");
        }
        if (users.existsByUsername(input.username())) {
            throw new BusinessException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "Tên đăng nhập đã được sử dụng",
                    Map.of("account.username", "Tên đăng nhập đã được sử dụng"));
        }
        UserAccount account = new UserAccount(input.username(), encoder.encode(input.password()), fullName, Role.RESIDENT);
        account.updateContact(fullName, input.email(), null);
        return users.saveAndFlush(account);
    }

    private Map<String, Object> intakeSnapshot(Household household, Resident head) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("householdId", household.getId());
        map.put("apartmentId", household.getApartment().getId());
        map.put("apartmentCode", household.getApartment().getCode());
        map.put("userId", household.getUser().getId());
        map.put("username", household.getUser().getUsername());
        map.put("moveInDate", household.getMoveInDate());
        map.put("note", household.getNote());
        map.put("representative", events.residentSnapshot(head));
        return map;
    }

    private Map<String, Object> householdSnapshot(Household household, Resident head, List<Resident> members) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("householdId", household.getId());
        map.put("apartmentId", household.getApartment().getId());
        map.put("apartmentCode", household.getApartment().getCode());
        map.put("userId", household.getUser().getId());
        map.put("moveInDate", household.getMoveInDate());
        map.put("moveOutDate", household.getMoveOutDate());
        map.put("active", household.isResiding());
        map.put("note", household.getNote());
        map.put("headId", head == null ? null : head.getId());
        map.put("headName", head == null ? null : head.getFullName());
        map.put("activeMemberCount", members.stream().filter(Resident::isActive).count());
        map.put("totalMemberCount", members.size());
        return map;
    }

    private static Map<String, Object> representativeSnapshot(
            UserAccount account,
            Resident head,
            String otherRelationship) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("accountId", account.getId());
        map.put("username", account.getUsername());
        map.put("accountActive", account.isActive());
        map.put("residentId", head == null ? null : head.getId());
        map.put("residentName", head == null ? null : head.getFullName());
        map.put("relationship", head == null ? null : head.getRelationship());
        map.put("relatedRelationship", otherRelationship);
        return map;
    }

    private static Resident resolveHead(Household household, List<Resident> members) {
        if (household.isResiding()) {
            return members.stream().filter(r -> r.isActive() && r.isHead()).findFirst().orElse(null);
        }
        return members.stream()
                .filter(Resident::isHead)
                .max(Comparator.comparing(Resident::getUpdatedAt).thenComparing(Resident::getId))
                .orElse(members.isEmpty() ? null : members.get(0));
    }

    private static Boolean parseResidingFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return switch (value.strip().toUpperCase(Locale.ROOT)) {
            case "TRUE", "ACTIVE", "RESIDING" -> Boolean.TRUE;
            case "FALSE", "INACTIVE", "MOVED_OUT" -> Boolean.FALSE;
            default -> throw QueryUtils.invalid("status", "Trạng thái hộ phải là ACTIVE hoặc INACTIVE");
        };
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND", "Không tìm thấy hộ gia đình", Map.of());
    }
}
