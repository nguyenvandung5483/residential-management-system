package com.bluemoon.modules.household.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.dto.CreateRegistrationRequest;
import com.bluemoon.modules.household.dto.EndRegistrationRequest;
import com.bluemoon.modules.household.dto.ResidenceRegistrationResponse;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.entity.RegistrationStatus;
import com.bluemoon.modules.household.entity.RegistrationType;
import com.bluemoon.modules.household.entity.ResidenceRegistration;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.household.repository.ResidenceRegistrationRepository;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.resident.service.ResidentValidator;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResidenceRegistrationService {
    private static final Set<String> SORT_FIELDS = Set.of("startDate", "endDate", "createdAt", "updatedAt");
    private static final Set<String> EFFECTIVE_STATES = Set.of("EFFECTIVE", "UPCOMING", "EXPIRED", "ENDED", "CANCELLED");
    private static final List<RegistrationType> TEMPORARY_TYPES = List.of(
            RegistrationType.TEMPORARY_RESIDENCE,
            RegistrationType.TEMPORARY_ABSENCE);

    private final ResidenceRegistrationRepository registrations;
    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final ResidentValidator residentValidator;
    private final UserRepository users;
    private final AdminWriteGuard adminGuard;
    private final ResidenceEventService events;

    public ResidenceRegistrationService(
            ResidenceRegistrationRepository registrations,
            HouseholdRepository households,
            ResidentRepository residents,
            ResidentValidator residentValidator,
            UserRepository users,
            AdminWriteGuard adminGuard,
            ResidenceEventService events) {
        this.registrations = registrations;
        this.households = households;
        this.residents = residents;
        this.residentValidator = residentValidator;
        this.users = users;
        this.adminGuard = adminGuard;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PageResponse<ResidenceRegistrationResponse> search(
            SessionUser actor,
            String q,
            Long householdId,
            Long residentId,
            String registrationType,
            String status,
            String effectiveState,
            LocalDate asOfDate,
            int page,
            int size,
            String sort) {
        UserAccount current = requireActiveAccountReadOnly(actor);
        Long scopedHouseholdId = householdId;
        if (current.getRole() == Role.RESIDENT) {
            Household ownHousehold = households.findActiveByUserId(current.getId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                            "Chỉ hộ gia đình đang cư trú mới có quyền xem đăng ký cư trú", Map.of()));
            if (householdId != null && !Objects.equals(householdId, ownHousehold.getId())) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                        "Bạn chỉ được xem đăng ký cư trú của hộ gia đình mình", Map.of());
            }
            if (residentId != null) {
                Resident targetResident = residents.findById(residentId).orElse(null);
                if (targetResident == null || !Objects.equals(targetResident.getHousehold().getId(), ownHousehold.getId())) {
                    throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                            "Bạn chỉ được xem nhân khẩu thuộc hộ gia đình mình", Map.of());
                }
            }
            scopedHouseholdId = ownHousehold.getId();
        } else if (current.getRole() != Role.ADMIN && current.getRole() != Role.STAFF) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Không có quyền truy cập danh sách đăng ký cư trú", Map.of());
        }

        RegistrationType typeFilter = QueryUtils.parseEnum(
                normalizeEnum(registrationType), RegistrationType.class, "registrationType",
                "Loại đăng ký phải là PERMANENT_RESIDENCE, TEMPORARY_RESIDENCE hoặc TEMPORARY_ABSENCE");
        RegistrationStatus statusFilter = QueryUtils.parseEnum(
                normalizeEnum(status), RegistrationStatus.class, "status",
                "Trạng thái đăng ký phải là ACTIVE, ENDED hoặc CANCELLED");
        String stateFilter = parseEffectiveState(effectiveState);
        LocalDate referenceDate = asOfDate != null ? asOfDate : LocalDate.now(ResidentValidator.VIETNAM_ZONE);
        String pattern = QueryUtils.toLikePattern(q, 120, "q", "Từ khóa tìm kiếm tối đa 120 ký tự", false);
        var pageable = QueryUtils.pageRequest(page, size, sort, SORT_FIELDS);
        var result = registrations.search(
                scopedHouseholdId,
                residentId,
                typeFilter,
                statusFilter,
                stateFilter,
                referenceDate,
                pattern,
                pageable);
        return PageResponse.from(result.map(item -> ResidenceRegistrationResponse.from(item, referenceDate)));
    }

    @Transactional(readOnly = true)
    public ResidenceRegistrationResponse detail(SessionUser actor, Long id, LocalDate asOfDate) {
        UserAccount current = requireActiveAccountReadOnly(actor);
        ResidenceRegistration registration = registrations.findDetailedById(id).orElseThrow(ResidenceRegistrationService::notFound);
        if (current.getRole() == Role.RESIDENT) {
            Household ownHousehold = households.findActiveByUserId(current.getId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                            "Chỉ hộ gia đình đang cư trú mới có quyền xem đăng ký cư trú", Map.of()));
            if (!Objects.equals(registration.getHousehold().getId(), ownHousehold.getId())) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                        "Bạn chỉ được xem đăng ký cư trú của hộ gia đình mình", Map.of());
            }
        } else if (current.getRole() != Role.ADMIN && current.getRole() != Role.STAFF) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Không có quyền xem chi tiết đăng ký cư trú", Map.of());
        }
        LocalDate referenceDate = asOfDate != null ? asOfDate : LocalDate.now(ResidentValidator.VIETNAM_ZONE);
        return ResidenceRegistrationResponse.from(registration, referenceDate);
    }

    @Transactional
    public ResidenceRegistrationResponse create(SessionUser actor, CreateRegistrationRequest body) {
        adminGuard.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được tạo đăng ký cư trú");
        return createReviewed(actor, body);
    }

    @Transactional
    public ResidenceRegistrationResponse createReviewed(SessionUser actor, CreateRegistrationRequest body) {
        UserAccount registrar = requireActiveAccount(actor);
        validateDates(body.registrationType(), body.startDate(), body.endDate());
        validateSubjectSelection(body);

        ResidenceTarget target = resolveAndLockTarget(body, registrar);
        Household household = target.household();
        Resident resident = target.resident();

        if (registrations.existsOverlappingActive(
                resident.getId(),
                body.registrationType(),
                body.startDate(),
                body.endDate(),
                null)) {
            throw new BusinessException(
                    HttpStatus.CONFLICT,
                    "REGISTRATION_OVERLAP",
                    "Nhân khẩu đã có đăng ký " + label(body.registrationType()) + " đang hiệu lực trong khoảng thời gian này",
                    Map.of("startDate", "Khoảng thời gian bị trùng với một đăng ký đang hiệu lực cùng loại"));
        }

        ResidenceRegistration registration = registrations.saveAndFlush(new ResidenceRegistration(
                resident,
                household,
                body.registrationType(),
                body.startDate(),
                body.endDate(),
                body.addressOrDestination(),
                body.reason(),
                registrar));

        events.record(
                resident.getId(),
                household.getId(),
                household.getApartment().getId(),
                "REGISTER_RESIDENCE",
                registration.getStartDate(),
                registration.getReason(),
                null,
                registrationSnapshot(registration),
                registrar.getId());

        return ResidenceRegistrationResponse.from(registration, LocalDate.now(ResidentValidator.VIETNAM_ZONE));
    }

    @Transactional
    public ResidenceRegistrationResponse end(SessionUser actor, Long id, EndRegistrationRequest body) {
        adminGuard.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được kết thúc đăng ký cư trú");
        UserAccount manager = requireActiveAccount(actor);
        ResidenceRegistration registration = registrations.findByIdForUpdate(id)
                .orElseThrow(ResidenceRegistrationService::notFound);
        if (registration.getStatus() != RegistrationStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.CONFLICT, "REGISTRATION_ALREADY_CLOSED",
                    "Đăng ký cư trú này đã kết thúc hoặc bị hủy trước đó", Map.of());
        }

        Map<String, Object> before = registrationSnapshot(registration);
        registration.closeOnDate(manager, body.effectiveDate());
        ResidenceRegistration saved = registrations.saveAndFlush(registration);

        events.record(
                saved.getResident().getId(),
                saved.getHousehold().getId(),
                saved.getHousehold().getApartment().getId(),
                "END_REGISTRATION",
                body.effectiveDate(),
                body.reason(),
                before,
                registrationSnapshot(saved),
                manager.getId());

        return ResidenceRegistrationResponse.from(saved, LocalDate.now(ResidentValidator.VIETNAM_ZONE));
    }

    @Transactional
    public void closeActiveTempRegistrationsForResident(
            Resident resident,
            LocalDate moveOutDate,
            String reason,
            UserAccount actor) {
        List<ResidenceRegistration> activeRegs = registrations.findActiveByResidentAndTypesForUpdate(
                resident.getId(), TEMPORARY_TYPES);
        closeRegistrationsBatch(activeRegs, moveOutDate, "Tự động kết thúc do nhân khẩu rời hộ: " + reason, actor);
    }

    @Transactional
    public void closeActiveTempRegistrationsForHousehold(
            Household household,
            LocalDate moveOutDate,
            String reason,
            UserAccount actor) {
        List<ResidenceRegistration> activeRegs = registrations.findActiveByHouseholdAndTypesForUpdate(
                household.getId(), TEMPORARY_TYPES);
        closeRegistrationsBatch(activeRegs, moveOutDate, "Tự động kết thúc do hộ chuyển đi: " + reason, actor);
    }

    private void closeRegistrationsBatch(
            List<ResidenceRegistration> activeRegs,
            LocalDate moveOutDate,
            String eventReason,
            UserAccount actor) {
        for (ResidenceRegistration registration : activeRegs) {
            Map<String, Object> before = registrationSnapshot(registration);
            registration.closeOnDate(actor, moveOutDate);
            ResidenceRegistration saved = registrations.saveAndFlush(registration);
            events.record(
                    saved.getResident().getId(),
                    saved.getHousehold().getId(),
                    saved.getHousehold().getApartment().getId(),
                    "END_REGISTRATION",
                    moveOutDate,
                    eventReason,
                    before,
                    registrationSnapshot(saved),
                    actor.getId());
        }
    }

    private ResidenceTarget resolveAndLockTarget(CreateRegistrationRequest body, UserAccount registrar) {
        if (body.residentId() != null) {
            Household household = (body.householdId() != null
                    ? households.findByIdForUpdate(body.householdId())
                    : households.findByResidentIdForUpdate(body.residentId()))
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "RESIDENT_NOT_FOUND",
                            "Không tìm thấy nhân khẩu", Map.of("residentId", "Không tìm thấy nhân khẩu")));
            Resident lockedResident = residents.findByIdForUpdate(body.residentId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "RESIDENT_NOT_FOUND",
                            "Không tìm thấy nhân khẩu", Map.of("residentId", "Không tìm thấy nhân khẩu")));
            if (body.householdId() != null && !Objects.equals(lockedResident.getHousehold().getId(), household.getId())) {
                throw QueryUtils.invalid("householdId", "Nhân khẩu không thuộc hộ gia đình đã chọn");
            }
            if (!household.isResiding()) {
                throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_MOVED_OUT",
                        "Hộ gia đình đã chuyển đi, không thể tạo đăng ký cư trú", Map.of());
            }
            if (!lockedResident.isActive()) {
                throw new BusinessException(HttpStatus.CONFLICT, "RESIDENT_INACTIVE",
                        "Nhân khẩu đã rời hộ hoặc qua đời, không thể đăng ký cư trú", Map.of());
            }
            return new ResidenceTarget(household, lockedResident);
        }

        if (body.householdId() == null) {
            throw QueryUtils.invalid("householdId", "Vui lòng chọn hộ gia đình để tiếp nhận nhân khẩu tạm trú mới");
        }
        Household household = households.findByIdForUpdate(body.householdId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND",
                        "Không tìm thấy hộ gia đình", Map.of("householdId", "Không tìm thấy hộ gia đình")));
        if (!household.isResiding()) {
            throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_MOVED_OUT",
                    "Hộ gia đình đã chuyển đi, không thể tiếp nhận nhân khẩu tạm trú", Map.of());
        }

        var guest = body.newResident();
        if (ResidentValidator.isHeadRelationship(guest.relationship())) {
            throw QueryUtils.invalid("newResident.relationship", "Nhân khẩu tạm trú mới không thể làm chủ hộ");
        }
        residentValidator.validateForActiveHousehold(
                guest.birthDate(),
                guest.gender(),
                guest.relationship(),
                false,
                guest.identityNumber(),
                null,
                "newResident.");
        String normalizedRelationship = ResidentValidator.normalizeRelationship(guest.relationship(), false);
        Resident createdResident = residents.saveAndFlush(new Resident(
                household,
                guest.fullName(),
                guest.birthDate(),
                guest.gender(),
                normalizedRelationship,
                guest.phone(),
                guest.identityNumber(),
                guest.note()));
        events.record(
                createdResident.getId(),
                household.getId(),
                household.getApartment().getId(),
                "MOVE_IN",
                body.startDate(),
                "Tiếp nhận nhân khẩu tạm trú: " + body.reason(),
                null,
                events.residentSnapshot(createdResident),
                registrar.getId());
        return new ResidenceTarget(household, createdResident);
    }

    private static void validateDates(RegistrationType type, LocalDate startDate, LocalDate endDate) {
        if (type != RegistrationType.PERMANENT_RESIDENCE && endDate == null) {
            throw QueryUtils.invalid("endDate", "Đăng ký tạm trú / tạm vắng bắt buộc có ngày kết thúc");
        }
        if (endDate != null && endDate.isBefore(startDate)) {
            throw QueryUtils.invalid("endDate", "Ngày kết thúc không được nhỏ hơn ngày bắt đầu");
        }
    }

    private static void validateSubjectSelection(CreateRegistrationRequest body) {
        if (body.residentId() != null && body.newResident() != null) {
            throw QueryUtils.invalid("residentId", "Chỉ chọn nhân khẩu có sẵn hoặc nhập nhân khẩu tạm trú mới");
        }
        if (body.residentId() == null && body.newResident() == null) {
            throw QueryUtils.invalid("residentId", "Vui lòng chọn nhân khẩu cần đăng ký");
        }
        if (body.newResident() != null && body.registrationType() != RegistrationType.TEMPORARY_RESIDENCE) {
            throw QueryUtils.invalid("newResident", "Chỉ hỗ trợ tiếp nhận nhân khẩu mới khi đăng ký tạm trú");
        }
    }

    private UserAccount requireActiveAccountReadOnly(SessionUser actor) {
        if (actor == null) {
            throw expired();
        }
        UserAccount current = users.findById(actor.id()).orElseThrow(ResidenceRegistrationService::expired);
        if (!current.isActive() || current.getAuthVersion() != actor.authVersion()) {
            throw expired();
        }
        return current;
    }

    private UserAccount requireActiveAccount(SessionUser actor) {
        if (actor == null) {
            throw expired();
        }
        UserAccount current = users.findLockedById(actor.id()).orElseThrow(ResidenceRegistrationService::expired);
        if (!current.isActive() || current.getAuthVersion() != actor.authVersion()) {
            throw expired();
        }
        return current;
    }

    public Map<String, Object> registrationSnapshot(ResidenceRegistration registration) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("registrationId", registration.getId());
        map.put("residentId", registration.getResident().getId());
        map.put("residentName", registration.getResident().getFullName());
        map.put("householdId", registration.getHousehold().getId());
        map.put("registrationType", registration.getRegistrationType().name());
        map.put("status", registration.getStatus().name());
        map.put("startDate", registration.getStartDate());
        map.put("endDate", registration.getEndDate());
        map.put("addressOrDestination", registration.getAddressOrDestination());
        return map;
    }

    private static String normalizeEnum(String value) {
        return value == null || value.isBlank() ? null : value.strip().toUpperCase(Locale.ROOT);
    }

    private static String parseEffectiveState(String value) {
        String normalized = normalizeEnum(value);
        if (normalized == null) {
            return null;
        }
        if (!EFFECTIVE_STATES.contains(normalized)) {
            throw QueryUtils.invalid("effectiveState",
                    "Trạng thái hiệu lực phải là EFFECTIVE, UPCOMING, EXPIRED, ENDED hoặc CANCELLED");
        }
        return normalized;
    }

    private static String label(RegistrationType type) {
        return switch (type) {
            case PERMANENT_RESIDENCE -> "thường trú";
            case TEMPORARY_RESIDENCE -> "tạm trú";
            case TEMPORARY_ABSENCE -> "tạm vắng";
        };
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "REGISTRATION_NOT_FOUND",
                "Không tìm thấy hồ sơ đăng ký cư trú", Map.of());
    }

    private static BusinessException expired() {
        return new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                "Thông tin đăng nhập đã thay đổi. Vui lòng đăng nhập lại", Map.of());
    }

    private record ResidenceTarget(Household household, Resident resident) {}
}
