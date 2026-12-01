package com.bluemoon.modules.apartment.service;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.apartment.dto.*;
import com.bluemoon.modules.apartment.entity.*;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.entity.HouseholdStatus;
import com.bluemoon.modules.household.repository.HouseholdRepository;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class ApartmentService {
    private final ApartmentRepository apartments;
    private final UserRepository users;
    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public ApartmentService(ApartmentRepository apartments, UserRepository users,
            HouseholdRepository households, ResidentRepository residents,
            org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.apartments = apartments;
        this.users = users;
        this.households = households;
        this.residents = residents;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageResponse<ApartmentResponse> list(SessionUser actor, String q, Integer floor, String status, int page, int size, String sort) {
        if (q.length() > 32) throw invalid("q", "Tìm kiếm mã căn tối đa 32 ký tự");
        if (floor != null && (floor < 1 || floor > 100)) throw invalid("floor", "Tầng từ 1 đến 100");
        if (page < 0 || size < 1 || size > 100) throw invalid("page", "Trang từ 0; số bản ghi mỗi trang từ 1 đến 100");
        ApartmentStatus filter = null;
        if (!status.isEmpty()) {
            try { filter = ApartmentStatus.valueOf(status); }
            catch (IllegalArgumentException error) { throw invalid("status", "Trạng thái phải là ACTIVE hoặc INACTIVE"); }
        }
        String[] order = sort.split(",", -1);
        if (order.length != 2 || !Set.of("code", "floor", "area", "status", "createdAt", "updatedAt").contains(order[0])
                || !Set.of("asc", "desc").contains(order[1])) throw invalid("sort", "Thứ tự sắp xếp chưa hợp lệ");
        String query = q.strip().toUpperCase(Locale.ROOT);
        String pattern = query.isEmpty() ? null : "%" + query.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        var sorting = Sort.by(Sort.Direction.fromString(order[1]), order[0]).and(Sort.by("id"));
        var apartmentPage = apartments.search(pattern, floor, filter, null,
                PageRequest.of(page, size, sorting));
        List<Long> apartmentIds = apartmentPage.getContent().stream().map(Apartment::getId).toList();
        Map<Long, Household> householdByApartment = new HashMap<>();
        Map<Long, Long> memberCounts = new HashMap<>();
        if (!apartmentIds.isEmpty()) {
            var foundHouseholds = households.findDetailedByApartmentIdIn(apartmentIds);
            for (Household h : foundHouseholds) {
                if (h.getApartment() != null) {
                    householdByApartment.put(h.getApartment().getId(), h);
                }
            }
            var householdIds = foundHouseholds.stream().map(Household::getId).toList();
            if (!householdIds.isEmpty()) {
                for (Object[] row : residents.countActiveByHouseholdIds(householdIds)) {
                    memberCounts.put((Long) row[0], (Long) row[1]);
                }
            }
        }
        return PageResponse.from(apartmentPage.map(apt -> {
            Household h = householdByApartment.get(apt.getId());
            long count = h == null ? 0L : memberCounts.getOrDefault(h.getId(), 0L);
            return ApartmentResponse.from(apt, h, count);
        }));
    }

    @Transactional(readOnly = true)
    public ApartmentDetailResponse detail(SessionUser actor, Long id) {
        var apartment = apartments.findById(id).orElseThrow(ApartmentService::notFound);
        return toDetail(apartment);
    }

    public PageResponse<ApartmentResponse.OwnerResponse> ownerCandidates(String q, int page) {
        throw legacyOwnerRemoved();
    }

    public ApartmentResponse assignOwner(SessionUser actor, Long id, Long userId) {
        throw legacyOwnerRemoved();
    }

    private static ApartmentException legacyOwnerRemoved() {
        return new ApartmentException(HttpStatus.GONE, "LEGACY_OWNER_REMOVED",
                "Use household intake to assign a resident account", Map.of());
    }

    @Transactional
    public ApartmentDetailResponse copyRepresentativeToPayer(SessionUser actor, Long id) {
        authorizeWrite(actor);
        var apartment = apartments.findLockedById(id).orElseThrow(ApartmentService::notFound);
        var household = households.findDetailedByApartmentId(id).orElse(null);
        if (household == null || household.getStatus() != HouseholdStatus.ACTIVE || household.getRepresentative() == null) {
            throw new ApartmentException(HttpStatus.UNPROCESSABLE_ENTITY, "HOUSEHOLD_REPRESENTATIVE_MISSING",
                    "Căn hộ chưa có hộ gia đình hoặc người đại diện để sao chép", Map.of());
        }
        Resident rep = household.getRepresentative();
        apartment.update(apartment.getCode(), apartment.getFloor(), apartment.getArea(), apartment.getStatus(),
                rep.getFullName(), rep.getPhone(), apartment.getPayerAddress());
        return toDetail(apartments.saveAndFlush(apartment));
    }

    @Transactional
    public ApartmentResponse create(SessionUser actor, ApartmentRequest body) {
        users.lockAccountManagement();
        authorizeWrite(actor);
        Long number = jdbc.queryForObject("select next_value from apartment_code_sequence where id=1 for update", Long.class);
        jdbc.update("update apartment_code_sequence set next_value=next_value+1 where id=1");
        var apartment = new Apartment();
        if (body.ownerUserId() != null) throw legacyOwnerRemoved();

        apartment.update(String.format(Locale.ROOT, "CH-%06d", number), body.floor(), body.area(), body.status(), body.payerName(), body.payerPhone(), body.payerAddress());
        apply(apartment, body);
        return ApartmentResponse.from(apartments.saveAndFlush(apartment));
    }

    @Transactional
    public ApartmentResponse update(SessionUser actor, Long id, ApartmentRequest body) {
        authorizeWrite(actor);
        var apartment = apartments.findLockedById(id).orElseThrow(ApartmentService::notFound);
        apply(apartment, body);
        return toSummary(apartments.saveAndFlush(apartment));
    }

    private ApartmentResponse toSummary(Apartment apartment) {
        var household = households.findDetailedByApartmentId(apartment.getId()).orElse(null);
        long count = household == null ? 0L : residents.countActiveByHouseholdId(household.getId());
        return ApartmentResponse.from(apartment, household, count);
    }

    private ApartmentDetailResponse toDetail(Apartment apartment) {
        var household = households.findDetailedByApartmentId(apartment.getId()).orElse(null);
        List<Resident> members = household == null ? List.of() : residents.findCurrentMembersByHouseholdId(household.getId());
        return ApartmentDetailResponse.from(apartment, household, members);
    }

    private void apply(Apartment apartment, ApartmentRequest body) {
        apartment.update(apartment.getCode(), body.floor(), body.area(), body.status(), body.payerName(), body.payerPhone(), body.payerAddress());
    }
    private void authorizeWrite(SessionUser actor) {
        // Recheck and lock the caller at write time, so revocation cannot race a write.
        var current = users.findLockedById(actor.id()).orElseThrow(ApartmentService::expired);
        if (!current.isActive() || current.getAuthVersion() != actor.authVersion()) throw expired();
        if (current.getRole() != Role.ADMIN) throw new ApartmentException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Chỉ quản trị viên được sửa căn hộ", Map.of());
    }
    private static ApartmentException expired() {
        return new ApartmentException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Thông tin đăng nhập đã thay đổi. Vui lòng đăng nhập lại", Map.of());
    }
    private static ApartmentException notFound() { return new ApartmentException(HttpStatus.NOT_FOUND, "APARTMENT_NOT_FOUND", "Không tìm thấy căn hộ", Map.of()); }
    private static ApartmentException invalid(String field, String message) { return new ApartmentException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, Map.of(field, message)); }
}
