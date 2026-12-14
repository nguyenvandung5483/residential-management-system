package com.bluemoon.modules.resident.service;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.household.service.ResidenceEventService;
import com.bluemoon.modules.household.service.ResidenceRegistrationService;
import com.bluemoon.modules.resident.dto.CreateResidentRequest;
import com.bluemoon.modules.resident.dto.MoveOutResidentRequest;
import com.bluemoon.modules.resident.dto.ResidentResponse;
import com.bluemoon.modules.resident.dto.UpdateResidentRequest;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResidentService {
    private static final Set<String> SORT_FIELDS = Set.of("fullName", "birthDate", "active", "createdAt", "updatedAt");

    private final ResidentRepository residents;
    private final HouseholdRepository households;
    private final ResidentValidator validator;
    private final UserRepository users;
    private final ResidenceEventService events;
    private final ResidenceRegistrationService registrations;
    private final com.bluemoon.modules.household.repository.ResidenceRegistrationRepository registrationRepository;

    public ResidentService(
            ResidentRepository residents,
            HouseholdRepository households,
            ResidentValidator validator,
            UserRepository users,
            ResidenceEventService events,
            ResidenceRegistrationService registrations,
            com.bluemoon.modules.household.repository.ResidenceRegistrationRepository registrationRepository) {
        this.residents = residents;
        this.households = households;
        this.validator = validator;
        this.users = users;
        this.events = events;
        this.registrations = registrations;
        this.registrationRepository = registrationRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<ResidentResponse> search(
            String q,
            String activeFilter,
            Long householdId,
            Long apartmentId,
            int page,
            int size,
            String sort) {
        if (q != null && q.length() > 120) {
            throw invalid("q", "Từ khóa tìm kiếm tối đa 120 ký tự");
        }
        if (page < 0 || size < 1 || size > 100) {
            throw invalid("page", "Trang từ 0; số bản ghi mỗi trang từ 1 đến 100");
        }
        Boolean active = parseActiveFilter(activeFilter);
        PageRequest pageable = pageRequest(page, size, sort);
        String pattern = toPattern(q);
        String status = activeFilter == null ? "" : activeFilter.strip().toUpperCase(Locale.ROOT);
        String residenceStatus = Set.of("PERMANENT_RESIDENCE", "TEMPORARY_RESIDENCE", "TEMPORARY_ABSENCE", "MOVED_OUT").contains(status) ? status : null;
        LocalDate today = LocalDate.now(ResidentValidator.VIETNAM_ZONE);
        var result = residents.search(pattern, active, householdId, apartmentId, residenceStatus, today, pageable);
        var types = effectiveTypes(result.getContent(), today);
        return PageResponse.from(result.map(resident -> response(resident, types.getOrDefault(resident.getId(), Set.of()))));
    }

    private Map<Long, Set<com.bluemoon.modules.household.entity.RegistrationType>> effectiveTypes(List<Resident> items, LocalDate today) {
        Map<Long, Set<com.bluemoon.modules.household.entity.RegistrationType>> types = new java.util.HashMap<>();
        if (!items.isEmpty()) {
            for (var registration : registrationRepository.findEffectiveForResidents(items.stream().map(Resident::getId).toList(), today)) {
                types.computeIfAbsent(registration.getResident().getId(), id -> new java.util.HashSet<>()).add(registration.getRegistrationType());
            }
        }
        return types;
    }

    private ResidentResponse response(Resident resident) {
        var types = effectiveTypes(List.of(resident), LocalDate.now(ResidentValidator.VIETNAM_ZONE));
        return response(resident, types.getOrDefault(resident.getId(), Set.of()));
    }

    private ResidentResponse response(Resident resident, Set<com.bluemoon.modules.household.entity.RegistrationType> types) {
        String status = "PERMANENT_RESIDENCE";
        if (!resident.isActive()) status = "MOVED_OUT";
        else if (types.contains(com.bluemoon.modules.household.entity.RegistrationType.TEMPORARY_ABSENCE)) status = "TEMPORARY_ABSENCE";
        else if (types.contains(com.bluemoon.modules.household.entity.RegistrationType.TEMPORARY_RESIDENCE)) status = "TEMPORARY_RESIDENCE";
        return ResidentResponse.from(resident, status);
    }

    @Transactional(readOnly = true)
    public ResidentResponse get(Long id) {
        Resident resident = residents.findByIdWithHousehold(id).orElseThrow(ResidentService::notFound);
        return response(resident);
    }

    @Transactional(readOnly = true)
    public List<com.bluemoon.modules.household.dto.ResidenceEventResponse> events(Long id) {
        if (!residents.existsById(id)) {
            throw notFound();
        }
        return events.listByResident(id);
    }

    @Transactional
    public ResidentResponse create(SessionUser actor, CreateResidentRequest body) {
        UserAccount manager = authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được thêm nhân khẩu");
        Resident saved = persistNewResident(body);
        events.record(
                saved.getId(),
                saved.getHousehold().getId(),
                saved.getHousehold().getApartment().getId(),
                "MOVE_IN",
                LocalDate.now(ResidentValidator.VIETNAM_ZONE),
                "Thêm nhân khẩu trực tiếp",
                null,
                events.residentSnapshot(saved),
                manager.getId());
        return response(saved);
    }

    @Transactional
    public Resident createReviewed(SessionUser actor, CreateResidentRequest body) {
        authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được duyệt thêm nhân khẩu");
        return persistNewResident(body);
    }

    @Transactional
    public ResidentResponse update(SessionUser actor, Long id, UpdateResidentRequest body) {
        UserAccount manager = authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được cập nhật nhân khẩu");
        Resident resident = residents.findByIdForUpdate(id).orElseThrow(ResidentService::notFound);
        Map<String, Object> beforeSnapshot = events.residentSnapshot(resident);
        Resident saved = applyUpdate(resident, body);
        events.record(
                saved.getId(),
                saved.getHousehold().getId(),
                saved.getHousehold().getApartment().getId(),
                "UPDATE",
                LocalDate.now(ResidentValidator.VIETNAM_ZONE),
                "Cập nhật thông tin nhân khẩu",
                beforeSnapshot,
                events.residentSnapshot(saved),
                manager.getId());
        return response(saved);
    }

    @Transactional
    public Resident updateReviewed(SessionUser actor, Long id, UpdateResidentRequest body) {
        authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được duyệt cập nhật nhân khẩu");
        Resident resident = residents.findByIdForUpdate(id).orElseThrow(ResidentService::notFound);
        return applyUpdate(resident, body);
    }

    @Transactional
    public ResidentResponse moveOut(SessionUser actor, Long id, MoveOutResidentRequest body) {
        UserAccount manager = authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được ghi nhận thành viên chuyển đi");
        return response(performMoveOut(manager, id, body));
    }

    @Transactional
    public Resident moveOutReviewed(SessionUser actor, Long id, MoveOutResidentRequest body) {
        UserAccount manager = authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được duyệt yêu cầu rời hộ");
        return performMoveOut(manager, id, body);
    }

    private Resident performMoveOut(UserAccount manager, Long id, MoveOutResidentRequest body) {
        Resident resident = residents.findByIdForUpdate(id).orElseThrow(ResidentService::notFound);
        Household household = resident.getHousehold();
        if (!household.isResiding()) {
            throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_MOVED_OUT",
                    "Hộ gia đình đã chuyển đi, không thể thao tác thêm trên thành viên", Map.of());
        }
        if (!resident.isActive()) {
            throw new BusinessException(HttpStatus.CONFLICT, "RESIDENT_ALREADY_INACTIVE",
                    "Nhân khẩu này đã được ghi nhận chuyển đi trước đó", Map.of());
        }
        if (resident.isHead()) {
            throw new BusinessException(HttpStatus.CONFLICT, "CANNOT_MOVE_OUT_REPRESENTATIVE",
                    "Không thể ghi nhận chuyển đi trực tiếp cho chủ hộ. Vui lòng đổi chủ hộ trước hoặc xác nhận cả hộ chuyển đi.",
                    Map.of());
        }
        LocalDate today = LocalDate.now(ResidentValidator.VIETNAM_ZONE);
        if (body.effectiveDate().isAfter(today)) {
            throw invalid("effectiveDate", "Ngày hiệu lực không được sau ngày hiện tại");
        }
        if (body.effectiveDate().isBefore(household.getMoveInDate())) {
            throw invalid("effectiveDate", "Ngày hiệu lực không được trước ngày hộ chuyển vào");
        }
        Map<String, Object> beforeSnapshot = events.residentSnapshot(resident);
        resident.deactivate(body.reason());
        Resident saved = residents.saveAndFlush(resident);
        registrations.closeActiveTempRegistrationsForResident(saved, body.effectiveDate(), body.reason(), manager);
        events.record(
                saved.getId(),
                household.getId(),
                household.getApartment().getId(),
                "MOVE_OUT",
                body.effectiveDate(),
                body.reason(),
                beforeSnapshot,
                events.residentSnapshot(saved),
                manager.getId());
        return saved;
    }

    private Resident persistNewResident(CreateResidentRequest body) {
        Household household = households.findByIdForUpdate(body.householdId()).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND", "Không tìm thấy hộ gia đình", Map.of()));
        if (!household.isResiding()) {
            throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_MOVED_OUT",
                    "Chỉ được thêm nhân khẩu vào hộ gia đình đang cư trú", Map.of());
        }
        validator.validateForActiveHousehold(
                body.birthDate(), body.gender(), body.relationship(), false, body.identityNumber(), null, "");
        String relationship = ResidentValidator.normalizeRelationship(body.relationship(), false);
        Resident resident = new Resident(
                household,
                body.fullName(),
                body.birthDate(),
                body.gender(),
                relationship,
                body.phone(),
                body.identityNumber(),
                body.note());
        return residents.saveAndFlush(resident);
    }

    private Resident applyUpdate(Resident resident, UpdateResidentRequest body) {
        Household household = resident.getHousehold();
        if (!household.isResiding()) {
            throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_MOVED_OUT",
                    "Không thể chỉnh sửa nhân khẩu của hộ gia đình đã chuyển đi", Map.of());
        }
        if (!resident.isActive()) {
            throw new BusinessException(HttpStatus.CONFLICT, "RESIDENT_ALREADY_INACTIVE",
                    "Không thể chỉnh sửa nhân khẩu đã chuyển đi", Map.of());
        }
        boolean currentlyHead = resident.isHead();
        if (currentlyHead && !ResidentValidator.isHeadRelationship(body.relationship())) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "CANNOT_DEMOTE_REPRESENTATIVE",
                    "Chủ hộ không thể đổi quan hệ trực tiếp tại đây; hãy sử dụng chức năng Đổi chủ hộ",
                    Map.of("relationship", "Vui lòng dùng chức năng Đổi chủ hộ để thay đổi chủ hộ"));
        }
        validator.validateForActiveHousehold(
                body.birthDate(),
                body.gender(),
                body.relationship(),
                currentlyHead,
                body.identityNumber(),
                resident.getId(),
                "");
        String normalizedRelationship = ResidentValidator.normalizeRelationship(body.relationship(), currentlyHead);
        String previousFullName = resident.getFullName();
        resident.updateProfile(
                body.fullName(),
                body.birthDate(),
                body.gender(),
                normalizedRelationship,
                body.phone(),
                body.identityNumber(),
                body.note());
        Resident saved = residents.saveAndFlush(resident);
        if (currentlyHead && !Objects.equals(previousFullName, saved.getFullName())) {
            UserAccount account = household.getUser();
            account.updateContact(saved.getFullName(), account.getEmail(), account.getPhone());
            users.saveAndFlush(account);
        }
        return saved;
    }

    private UserAccount authorizeManagement(SessionUser actor, String forbiddenMessage) {
        UserAccount current = users.findLockedById(actor.id()).orElseThrow(ResidentService::expired);
        if (!current.isActive() || current.getAuthVersion() != actor.authVersion()) {
            throw expired();
        }
        if (current.getRole() != Role.ADMIN && current.getRole() != Role.STAFF) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", forbiddenMessage, Map.of());
        }
        return current;
    }

    private static Boolean parseActiveFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return switch (value.strip().toUpperCase(Locale.ROOT)) {
            case "TRUE", "ACTIVE", "RESIDING" -> Boolean.TRUE;
            case "FALSE", "INACTIVE", "MOVED_OUT" -> Boolean.FALSE;
            case "PERMANENT_RESIDENCE", "TEMPORARY_RESIDENCE", "TEMPORARY_ABSENCE" -> Boolean.TRUE;
            default -> throw invalid("active", "Trạng thái cư trú phải là true hoặc false");
        };
    }

    private static PageRequest pageRequest(int page, int size, String sort) {
        String[] parts = (sort == null || sort.isBlank() ? "fullName,asc" : sort).split(",", -1);
        if (parts.length != 2 || !SORT_FIELDS.contains(parts[0])
                || (!"asc".equalsIgnoreCase(parts[1]) && !"desc".equalsIgnoreCase(parts[1]))) {
            throw invalid("sort", "Thứ tự sắp xếp chưa hợp lệ");
        }
        Sort sorting = Sort.by(Sort.Direction.fromString(parts[1]), parts[0]).and(Sort.by("id"));
        return PageRequest.of(page, size, sorting);
    }

    private static String toPattern(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        String normalized = q.strip().toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + normalized + "%";
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "RESIDENT_NOT_FOUND", "Không tìm thấy nhân khẩu", Map.of());
    }

    private static BusinessException invalid(String field, String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, Map.of(field, message));
    }

    private static BusinessException expired() {
        return new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                "Thông tin đăng nhập đã thay đổi. Vui lòng đăng nhập lại", Map.of());
    }
}
