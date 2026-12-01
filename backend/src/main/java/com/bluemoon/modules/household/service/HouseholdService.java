package com.bluemoon.modules.household.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.apartment.entity.ApartmentStatus;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.household.dto.*;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.entity.HouseholdStatus;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.entity.ResidentStatus;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.resident.service.ResidentValidator;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class HouseholdService {
    private static final Set<String> SORT_FIELDS = Set.of("code", "status", "moveInDate", "createdAt", "updatedAt");
    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final ApartmentRepository apartments;
    private final ResidentValidator residentValidator;
    private final AdminWriteGuard adminGuard;
    private final JdbcTemplate jdbc;
    private final com.bluemoon.modules.user.repository.UserRepository users;
    private final org.springframework.security.crypto.password.PasswordEncoder encoder;

    public HouseholdService(HouseholdRepository households, ResidentRepository residents,
            ApartmentRepository apartments, ResidentValidator residentValidator,
            AdminWriteGuard adminGuard, JdbcTemplate jdbc,
            com.bluemoon.modules.user.repository.UserRepository users,
            org.springframework.security.crypto.password.PasswordEncoder encoder) {
        this.households = households;
        this.residents = residents;
        this.apartments = apartments;
        this.residentValidator = residentValidator;
        this.adminGuard = adminGuard;
        this.jdbc = jdbc;
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public PageResponse<HouseholdResponse> list(SessionUser actor, String q, String status, Long apartmentId,
            int page, int size, String sort) {
        String pattern = QueryUtils.toLikePattern(q, 120, "q", "Từ khóa tìm kiếm tối đa 120 ký tự", false);
        HouseholdStatus filterStatus = QueryUtils.parseEnum(status, HouseholdStatus.class,
                "status", "Trạng thái hộ phải là ACTIVE hoặc INACTIVE");
        var pageable = QueryUtils.pageRequest(page, size, sort, SORT_FIELDS);
        Long ownerId = null;
        var resultPage = households.search(pattern, filterStatus, apartmentId, ownerId, pageable);
        var ids = resultPage.getContent().stream().map(Household::getId).toList();
        Map<Long, Long> counts = countMembers(ids);
        return PageResponse.from(resultPage.map(h -> HouseholdResponse.from(h, counts.getOrDefault(h.getId(), 0L))));
    }

    @Transactional(readOnly = true)
    public HouseholdDetailResponse detail(SessionUser actor, Long id) {
        var household = households.findDetailedById(id).orElseThrow(HouseholdService::notFound);

        var members = residents.findCurrentMembersByHouseholdId(household.getId());
        return HouseholdDetailResponse.from(household, members);
    }

    @Transactional(readOnly = true)
    public PageResponse<ApartmentCandidateResponse> apartmentCandidates(String q, int page) {
        if (page < 0) {
            throw QueryUtils.invalid("page", "Trang phải từ 0");
        }
        String pattern = QueryUtils.toLikePattern(q, 32, "q", "Tìm kiếm mã căn tối đa 32 ký tự", true);
        var pageable = PageRequest.of(page, 20, Sort.by("code").and(Sort.by("id")));
        return PageResponse.from(apartments.searchVacantActive(pattern, pageable).map(ApartmentCandidateResponse::from));
    }

    @Transactional
    public HouseholdDetailResponse create(SessionUser actor, CreateHouseholdRequest body) {
        adminGuard.authorizeManagement(actor, "Chỉ Ban quản trị được tiếp nhận chủ hộ");

        var apartment = apartments.findLockedById(body.apartmentId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "APARTMENT_NOT_FOUND",
                        "Không tìm thấy căn hộ", Map.of("apartmentId", "Không tìm thấy căn hộ")));
        if (apartment.getStatus() != ApartmentStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "APARTMENT_INACTIVE",
                    "Căn hộ đã ngừng sử dụng, không thể lập hộ gia đình mới",
                    Map.of("apartmentId", "Căn hộ đã ngừng sử dụng"));
        }
        if (households.existsByApartmentId(apartment.getId())) {
            throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_APARTMENT_OCCUPIED",
                    "Căn hộ đã có hộ gia đình hiện tại",
                    Map.of("apartmentId", "Căn hộ đã có hộ gia đình hiện tại"));
        }

        var repInput = body.representative();
        ResidentStatus repStatus = residentValidator.validateForActiveHousehold(
                repInput.dateOfBirth(), repInput.status(), repInput.nationalId(), null, "representative.");

        String code = resolveCode(body.code());
        var household = new Household(code, apartment, HouseholdStatus.ACTIVE, body.moveInDate(), body.note());
        if (body.account() == null) throw QueryUtils.invalid("account", "Vui lòng nhập tài khoản chủ hộ");
        var input = body.account();
        if (input.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw QueryUtils.invalid("account.password", "Mật khẩu tối đa 72 byte UTF-8");
        }
        if (users.existsByUsername(input.username())) {
            throw new BusinessException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "Tên đăng nhập đã được sử dụng",
                    Map.of("account.username", "Tên đăng nhập đã được sử dụng"));
        }
        var account = new com.bluemoon.modules.user.entity.UserAccount(input.username(), encoder.encode(input.password()), repInput.fullName(), Role.RESIDENT);
        account.updateContact(repInput.fullName(), input.email(), null);
        household.assignUser(users.saveAndFlush(account));
        households.saveAndFlush(household);

        var representative = new Resident(
                household,
                repInput.fullName(),
                repInput.dateOfBirth(),
                repInput.gender(),
                "HEAD",
                repInput.phone(),
                repInput.nationalId(),
                repStatus,
                repInput.note()
        );
        residents.saveAndFlush(representative);

        household.assignRepresentative(representative);
        households.saveAndFlush(household);

        return HouseholdDetailResponse.from(household, List.of(representative));
    }

    @Transactional
    public HouseholdDetailResponse update(SessionUser actor, Long id, UpdateHouseholdRequest body) {
        adminGuard.authorizeAdmin(actor, "Chỉ quản trị viên được cập nhật hộ gia đình");
        var household = households.findLockedById(id).orElseThrow(HouseholdService::notFound);
        if (household.getStatus() != HouseholdStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "HOUSEHOLD_INACTIVE",
                    "Hộ gia đình đã ngừng cư trú, không thể chỉnh sửa", Map.of());
        }
        household.updateDetails(body.moveInDate(), body.note());
        households.saveAndFlush(household);
        var detailed = households.findDetailedById(id).orElseThrow(HouseholdService::notFound);
        var members = residents.findCurrentMembersByHouseholdId(id);
        return HouseholdDetailResponse.from(detailed, members);
    }

    @Transactional
    public HouseholdDetailResponse changeRepresentative(SessionUser actor, Long id, ChangeRepresentativeRequest body) {
        adminGuard.authorizeAdmin(actor, "Chỉ quản trị viên được đổi người đại diện hộ");
        var household = households.findLockedById(id).orElseThrow(HouseholdService::notFound);
        if (household.getStatus() != HouseholdStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "HOUSEHOLD_INACTIVE",
                    "Hộ gia đình đã ngừng cư trú, không thể đổi người đại diện", Map.of());
        }
        var nextRep = residents.findLockedById(body.residentId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "RESIDENT_NOT_FOUND",
                        "Không tìm thấy cư dân", Map.of("residentId", "Không tìm thấy cư dân")));
        if (nextRep.getHousehold() == null || !nextRep.getHousehold().getId().equals(household.getId())) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "REPRESENTATIVE_NOT_IN_HOUSEHOLD",
                    "Người đại diện phải là thành viên thuộc hộ gia đình này",
                    Map.of("residentId", "Người đại diện phải là thành viên thuộc hộ gia đình này"));
        }
        if (nextRep.getStatus() == ResidentStatus.MOVED_OUT) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "REPRESENTATIVE_MOVED_OUT",
                    "Cư dân đã chuyển đi không thể làm người đại diện",
                    Map.of("residentId", "Cư dân đã chuyển đi không thể làm người đại diện"));
        }

        Resident previousRep = household.getRepresentative();
        if (previousRep == null || !previousRep.getId().equals(nextRep.getId())) {
            // A linked login cannot silently become the new person's account.
            if (household.getUser() != null) {
                if (body.account() == null) throw QueryUtils.invalid("account", "Cần cấp tài khoản riêng cho chủ hộ mới");
                var input = body.account();
                if (input.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
                    throw QueryUtils.invalid("account.password", "Mật khẩu tối đa 72 byte UTF-8");
                }
                if (users.existsByUsername(input.username())) {
                    throw new BusinessException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "Tên đăng nhập đã được sử dụng", Map.of("account.username", "Tên đăng nhập đã được sử dụng"));
                }
                var oldAccount = users.findLockedById(household.getUser().getId()).orElseThrow();
                oldAccount.changeActive(false);
                var newAccount = new com.bluemoon.modules.user.entity.UserAccount(input.username(), encoder.encode(input.password()), nextRep.getFullName(), Role.RESIDENT);
                newAccount.updateContact(nextRep.getFullName(), input.email(), null);
                household.assignUser(users.saveAndFlush(newAccount));
            }
            if (previousRep != null && "HEAD".equals(previousRep.getRelationship())) {
                previousRep.changeRelationship("Thành viên");
                residents.saveAndFlush(previousRep);
            }
            nextRep.changeRelationship("HEAD");
            residents.saveAndFlush(nextRep);
            household.assignRepresentative(nextRep);
            households.saveAndFlush(household);
        }

        var detailed = households.findDetailedById(id).orElseThrow(HouseholdService::notFound);
        var members = residents.findCurrentMembersByHouseholdId(id);
        return HouseholdDetailResponse.from(detailed, members);
    }

    private String resolveCode(String requestedCode) {
        if (requestedCode != null) {
            if (households.existsByCode(requestedCode)) {
                throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_CODE_TAKEN",
                        "Mã hộ gia đình đã được sử dụng", Map.of("code", "Mã hộ gia đình đã được sử dụng"));
            }
            return requestedCode;
        }
        Long number = jdbc.queryForObject("select next_value from household_code_sequence where id=1 for update", Long.class);
        jdbc.update("update household_code_sequence set next_value=next_value+1 where id=1");
        return String.format(Locale.ROOT, "HG-%06d", number);
    }

    private Map<Long, Long> countMembers(List<Long> householdIds) {
        if (householdIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : residents.countActiveByHouseholdIds(householdIds)) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND", "Không tìm thấy hộ gia đình", Map.of());
    }
}
