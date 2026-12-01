package com.bluemoon.modules.apartment.service;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.apartment.dto.*;
import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.household.dto.ResidenceEventResponse;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.household.service.ResidenceEventService;
import com.bluemoon.modules.resident.dto.ResidentResponse;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ApartmentService {
    public record Statistics(long total, long occupied, long vacant) {}
    public record ResidenceHistory(String id, String headName, java.time.LocalDate moveInDate, java.time.LocalDate moveOutDate, boolean current) {}

    private void authorizeManagementRead(SessionUser actor) {
        if (actor.role() != Role.ADMIN && actor.role() != Role.STAFF)
            throw new ApartmentException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Không có quyền xem dữ liệu quản lý căn hộ", Map.of());
    }

    @Transactional(readOnly = true)
    public Statistics statistics(SessionUser actor) {
        authorizeManagementRead(actor);
        long total = apartments.count();
        long occupied = apartments.countOccupied();
        return new Statistics(total, occupied, total - occupied);
    }

    @Transactional(readOnly = true)
    public List<ResidenceHistory> history(SessionUser actor, Long id) {
        authorizeManagementRead(actor);
        if (!apartments.existsById(id)) throw notFound();
        List<Household> history = households.findHistoryByApartmentId(id);
        if (history.isEmpty()) return List.of();
        Map<Long, List<Resident>> byHousehold = residents.findByHouseholdIdInOrderByIdAsc(
                history.stream().map(Household::getId).toList())
                .stream().collect(Collectors.groupingBy(r -> r.getHousehold().getId()));
        return history.stream().map(h -> {
            List<Resident> members = byHousehold.getOrDefault(h.getId(), List.of());
            Resident head = resolveHead(h, members);
            return new ResidenceHistory(
                    h.getId().toString(),
                    head == null ? null : head.getFullName(),
                    h.getMoveInDate(),
                    h.getMoveOutDate(),
                    h.isResiding());
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<ResidenceEventResponse> events(SessionUser actor, Long id) {
        authorizeManagementRead(actor);
        if (!apartments.existsById(id)) throw notFound();
        return residenceEvents.listByApartment(id);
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

    private final ApartmentRepository apartments;
    private final UserRepository users;
    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final ResidenceEventService residenceEvents;

    public ApartmentService(ApartmentRepository apartments, UserRepository users,
            HouseholdRepository households, ResidentRepository residents,
            ResidenceEventService residenceEvents) {
        this.apartments = apartments;
        this.users = users;
        this.households = households;
        this.residents = residents;
        this.residenceEvents = residenceEvents;
    }

    @Transactional(readOnly = true)
    public PageResponse<ApartmentResponse> list(SessionUser actor, String q, Integer floor, String occupancy, int page, int size, String sort) {
        if (q.length() > 32) throw invalid("q", "Tìm kiếm mã căn tối đa 32 ký tự");
        if (floor != null && (floor < 1 || floor > 30)) throw invalid("floor", "Tầng từ 1 đến 30");
        if (page < 0 || size < 1 || size > 100) throw invalid("page", "Trang từ 0; số bản ghi mỗi trang từ 1 đến 100");
        Boolean occupiedFilter = switch (occupancy) {
            case "" -> null;
            case "OCCUPIED" -> Boolean.TRUE;
            case "VACANT" -> Boolean.FALSE;
            default -> throw invalid("occupancy", "Tình trạng ở phải là VACANT hoặc OCCUPIED");
        };
        String[] order = sort.split(",", -1);
        if (order.length != 2 || !Set.of("code", "floor", "area", "createdAt", "updatedAt").contains(order[0])
                || !Set.of("asc", "desc").contains(order[1])) throw invalid("sort", "Thứ tự sắp xếp chưa hợp lệ");
        String query = q.strip().toUpperCase(Locale.ROOT);
        String pattern = query.isEmpty() ? null : "%" + query.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        var sorting = Sort.by(Sort.Direction.fromString(order[1]), order[0]).and(Sort.by("id"));
        Long residentUserId = actor.role() == Role.RESIDENT ? actor.id() : null;
        var apartmentPage = apartments.search(pattern, floor, occupiedFilter, residentUserId,
                PageRequest.of(page, size, sorting));
        List<Long> apartmentIds = apartmentPage.getContent().stream().map(Apartment::getId).toList();
        Map<Long, Household> householdByApartment = new HashMap<>();
        Map<Long, List<Resident>> activeMembersByHousehold = new HashMap<>();
        if (!apartmentIds.isEmpty()) {
            var foundHouseholds = households.findActiveByApartmentIds(apartmentIds);
            for (Household h : foundHouseholds) {
                if (h.getApartment() != null && h.isResiding()) {
                    householdByApartment.put(h.getApartment().getId(), h);
                }
            }
            var householdIds = householdByApartment.values().stream().map(Household::getId).toList();
            if (!householdIds.isEmpty()) {
                for (Resident member : residents.findByHouseholdIdInOrderByIdAsc(householdIds)) {
                    if (member.isActive()) {
                        activeMembersByHousehold.computeIfAbsent(member.getHousehold().getId(), key -> new java.util.ArrayList<>()).add(member);
                    }
                }
            }
        }
        return PageResponse.from(apartmentPage.map(apt -> {
            Household h = householdByApartment.get(apt.getId());
            if (h == null) {
                return ApartmentResponse.from(apt, null, null, 0);
            }
            List<Resident> activeMembers = activeMembersByHousehold.getOrDefault(h.getId(), List.of());
            Resident rep = activeMembers.stream().filter(Resident::isHead).findFirst().orElse(null);
            return ApartmentResponse.from(apt, h, rep, activeMembers.size());
        }));
    }

    @Transactional(readOnly = true)
    public ApartmentDetailResponse detail(SessionUser actor, Long id) {
        if (actor.role() == Role.RESIDENT) {
            var ownHousehold = households.findActiveByUserId(actor.id()).orElse(null);
            if (ownHousehold == null || ownHousehold.getApartment() == null || !ownHousehold.getApartment().getId().equals(id)) {
                throw new ApartmentException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Bạn chỉ được xem thông tin căn hộ của hộ gia đình đang cư trú", Map.of());
            }
            return toDetail(ownHousehold.getApartment());
        }
        var apartment = apartments.findById(id).orElseThrow(ApartmentService::notFound);
        return toDetail(apartment);
    }

    @Transactional
    public ApartmentResponse create(SessionUser actor, ApartmentRequest body) {
        authorizeWrite(actor);
        if (apartments.existsByCode(body.code())) {
            throw ApartmentException.duplicateCode();
        }
        var apartment = new Apartment();
        apply(apartment, body);
        return ApartmentResponse.from(apartments.saveAndFlush(apartment), null, null, 0);
    }

    @Transactional
    public ApartmentResponse update(SessionUser actor, Long id, ApartmentRequest body) {
        authorizeWrite(actor);
        var apartment = apartments.findLockedById(id).orElseThrow(ApartmentService::notFound);
        if (apartments.existsByCodeAndIdNot(body.code(), id)) {
            throw ApartmentException.duplicateCode();
        }
        apply(apartment, body);
        return toSummary(apartments.saveAndFlush(apartment));
    }

    private ApartmentResponse toSummary(Apartment apartment) {
        var household = households.findActiveByApartmentId(apartment.getId()).orElse(null);
        if (!ApartmentResponse.isResiding(household)) {
            return ApartmentResponse.from(apartment, null, null, 0);
        }
        var members = residents.findByHouseholdIdAndActiveTrueOrderByIdAsc(household.getId());
        var rep = members.stream().filter(Resident::isHead).findFirst().orElse(null);
        return ApartmentResponse.from(apartment, household, rep, members.size());
    }

    private ApartmentDetailResponse toDetail(Apartment apartment) {
        var household = households.findActiveByApartmentId(apartment.getId()).orElse(null);
        if (!ApartmentResponse.isResiding(household)) {
            return ApartmentDetailResponse.from(apartment, null, null, List.of());
        }
        var activeMembers = residents.findByHouseholdIdAndActiveTrueOrderByIdAsc(household.getId());
        var rep = activeMembers.stream().filter(Resident::isHead).findFirst().orElse(null);
        var members = activeMembers.stream().map(ResidentResponse::from).toList();
        return ApartmentDetailResponse.from(apartment, household, rep, members);
    }

    private void apply(Apartment apartment, ApartmentRequest body) {
        apartment.update(body.code(), body.floor(), body.area());
    }
    private void authorizeWrite(SessionUser actor) {
        // Recheck and lock the caller at write time, so revocation cannot race a write.
        var current = users.findLockedById(actor.id()).orElseThrow(ApartmentService::expired);
        if (!current.isActive() || current.getAuthVersion() != actor.authVersion()) throw expired();
        if (current.getRole() != Role.ADMIN && current.getRole() != Role.STAFF) {
            throw new ApartmentException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Chỉ quản trị viên hoặc nhân viên được thêm hoặc sửa căn hộ", Map.of());
        }
    }
    private static ApartmentException expired() {
        return new ApartmentException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Thông tin đăng nhập đã thay đổi. Vui lòng đăng nhập lại", Map.of());
    }
    private static ApartmentException notFound() { return new ApartmentException(HttpStatus.NOT_FOUND, "APARTMENT_NOT_FOUND", "Không tìm thấy căn hộ", Map.of()); }
    private static ApartmentException invalid(String field, String message) { return new ApartmentException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, Map.of(field, message)); }
}
