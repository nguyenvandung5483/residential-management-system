package com.bluemoon.modules.user.service;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.user.dto.*;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

@Service
public class UserManagementService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final com.bluemoon.modules.apartment.repository.ApartmentRepository apartments;
    private final com.bluemoon.modules.household.repository.HouseholdRepository households;
    private final ProfileService profiles;
    public UserManagementService(UserRepository users, PasswordEncoder encoder, com.bluemoon.modules.apartment.repository.ApartmentRepository apartments,
            com.bluemoon.modules.household.repository.HouseholdRepository households, ProfileService profiles) {
        this.users = users;
        this.encoder = encoder;
        this.apartments = apartments;
        this.households = households;
        this.profiles = profiles;
    }

    @Transactional(readOnly = true)
    public PageResponse<ManagedUserResponse> list(SessionUser actor, String q, String role, String status, int page, int size, String sort) {
        if (page < 0 || size < 1 || size > 100) throw invalid("page", "Trang phải từ 0; số bản ghi mỗi trang từ 1 đến 100");
        if (q.length() > 120) throw invalid("q", "Tìm kiếm tối đa 120 ký tự");
        Role filterRole = null;
        if (!role.isEmpty()) {
            try { filterRole = Role.valueOf(role); }
            catch (IllegalArgumentException error) { throw invalid("role", "Vai trò phải là ADMIN, STAFF hoặc RESIDENT"); }
        }
        if (actor.role() == Role.STAFF) {
            if (filterRole != null && filterRole != Role.RESIDENT) throw staffScope();
            filterRole = Role.RESIDENT;
        } else if (actor.role() != Role.ADMIN) throw staffScope();
        Boolean active = switch (status) {
            case "" -> null;
            case "ACTIVE" -> true;
            case "INACTIVE" -> false;
            default -> throw invalid("status", "Trạng thái phải là ACTIVE hoặc INACTIVE");
        };
        String[] order = sort.split(",", -1);
        if (order.length != 2 || !Set.of("username", "fullName", "role", "active", "createdAt", "updatedAt").contains(order[0])
                || !Set.of("asc", "desc").contains(order[1])) throw invalid("sort", "Thứ tự sắp xếp chưa hợp lệ");
        var sorting = Sort.by(Sort.Direction.fromString(order[1]), order[0]).and(Sort.by("id"));
        String query = q.strip().toLowerCase(java.util.Locale.ROOT);
        String pattern = query.isEmpty() ? null : "%" + query.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return PageResponse.from(users.search(pattern, filterRole, active, PageRequest.of(page, size, sorting)).map(this::response));
    }

    @Transactional
    public ManagedUserResponse create(SessionUser actor, CreateUserRequest body) {
        var manager = authorizeWrite(actor);
        validateAssignableRole(body.role());
        if (manager.getRole() == Role.STAFF && body.role() != Role.RESIDENT) throw staffScope();
        if (body.password().getBytes(StandardCharsets.UTF_8).length > 72) throw invalid("password", "Mật khẩu tối đa 72 byte UTF-8");
        if (users.existsByUsername(body.username())) {
            throw new UserManagementException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "Tên đăng nhập đã được sử dụng", Map.of("username", "Tên đăng nhập đã được sử dụng"));
        }
        var user = new UserAccount(body.username(), encoder.encode(body.password()), body.fullName(), body.role());
        return ManagedUserResponse.from(users.saveAndFlush(user));
    }

    @Transactional
    public ManagedUserResponse updateContact(SessionUser actor, Long id, UpdateProfileRequest body) {
        var manager = authorizeWrite(actor);
        var user = target(id);
        requireTargetScope(manager, user);
        if (user.getRole() == Role.RESIDENT) {
            var official = profiles.readOwnProfile(id).orElseThrow(UserManagementService::expired);
            if (!java.util.Objects.equals(official.fullName(), body.fullName())) {
                throw invalid("fullName", "Sửa họ tên cư dân tại hồ sơ nhân khẩu theo quy trình xét duyệt");
            }
        }
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.STAFF && body.phone() != null) {
            throw invalid("phone", "Số điện thoại cư dân được quản lý trong hồ sơ nhân khẩu");
        }
        user.updateContact(body.fullName(), body.email(), body.phone());
        return response(users.saveAndFlush(user));
    }

    @Transactional
    public ManagedUserResponse changeRole(SessionUser actor, Long id, Role role) {
        var manager = authorizeWrite(actor);
        if (manager.getRole() != Role.ADMIN) throw staffScope();
        validateAssignableRole(role);
        var user = target(id);
        if (role != Role.ADMIN) protectLastAdmin(user);
        if (role != Role.RESIDENT && households.findByUserId(id).isPresent()) {
            throw new UserManagementException(HttpStatus.CONFLICT, "RESIDENT_HAS_HOUSEHOLD", "Tài khoản đang đại diện hộ gia đình; cần xử lý liên kết hộ trước khi đổi vai trò", Map.of());
        }
        if (role != user.getRole() && apartments.existsByOwnerId(id)) {
            throw new UserManagementException(HttpStatus.CONFLICT, "LEGACY_APARTMENT_LINK", "Cần xử lý liên kết căn hộ cũ trước khi đổi vai trò", Map.of());
        }
        user.changeRole(role);
        return ManagedUserResponse.from(users.saveAndFlush(user));
    }

    @Transactional
    public ManagedUserResponse changeStatus(SessionUser actor, Long id, boolean active) {
        var manager = authorizeWrite(actor);
        var user = target(id);
        requireTargetScope(manager, user);
        if (!active) protectLastAdmin(user);
        if (!active && user.getRole() == Role.RESIDENT) {
            var household = households.findLockedByUserId(id).orElse(null);
            if (household != null && household.getStatus() == com.bluemoon.modules.household.entity.HouseholdStatus.ACTIVE) {
                throw new UserManagementException(HttpStatus.CONFLICT, "HOUSEHOLD_STILL_RESIDING",
                        "Chỉ được khóa tài khoản cư dân sau khi hộ gia đình đã chuyển đi", Map.of());
            }
        }
        user.changeActive(active);
        return ManagedUserResponse.from(users.saveAndFlush(user));
    }

    private static void validateAssignableRole(Role role) {
        if (role == null) {
            throw invalid("role", "Chỉ được cấp vai trò ADMIN, STAFF hoặc RESIDENT");
        }
    }

    private UserAccount authorizeWrite(SessionUser actor) {
        // All management writers take the same permanent lock before reading the invariant.
        // Then lock and recheck the caller so a request already in flight cannot retain revoked rights.
        users.lockAccountManagement();
        var current = users.findLockedById(actor.id()).orElseThrow(UserManagementService::expired);
        if (!current.isActive() || current.getAuthVersion() != actor.authVersion()) throw expired();
        if (current.getRole() != Role.ADMIN && current.getRole() != Role.STAFF) throw staffScope();
        return current;
    }

    private static void requireTargetScope(UserAccount manager, UserAccount target) {
        if (manager.getRole() == Role.STAFF && target.getRole() != Role.RESIDENT) throw staffScope();
    }

    private static UserManagementException staffScope() {
        return new UserManagementException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Nhân viên chỉ được cấp, sửa liên hệ và khóa/mở tài khoản RESIDENT; không được đổi quyền", Map.of());
    }

    private ManagedUserResponse response(UserAccount account) {
        if (account.getRole() != Role.RESIDENT) return ManagedUserResponse.from(account);
        var profile = profiles.readOwnProfile(account.getId()).orElseThrow(UserManagementService::expired);
        return new ManagedUserResponse(profile.id(), profile.username(), profile.fullName(), profile.email(),
                profile.phone(), profile.role(), account.isActive(), profile.createdAt(), profile.updatedAt());
    }

    private UserAccount target(Long id) {
        return users.findLockedById(id).orElseThrow(() -> new UserManagementException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy tài khoản", Map.of()));
    }
    private void protectLastAdmin(UserAccount target) {
        if (target.isActive() && target.getRole() == Role.ADMIN && users.countByRoleAndActiveTrue(Role.ADMIN) <= 1) {
            throw new UserManagementException(HttpStatus.CONFLICT, "LAST_ACTIVE_ADMIN", "Cần giữ ít nhất một quản trị viên đang hoạt động", Map.of());
        }
    }
    private static UserManagementException invalid(String field, String message) {
        return new UserManagementException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, Map.of(field, message));
    }
    private static UserManagementException expired() {
        return new UserManagementException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Thông tin đăng nhập đã thay đổi. Vui lòng đăng nhập lại", Map.of());
    }
}
