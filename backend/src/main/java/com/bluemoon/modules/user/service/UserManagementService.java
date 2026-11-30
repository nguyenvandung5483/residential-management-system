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
    public UserManagementService(UserRepository users, PasswordEncoder encoder, com.bluemoon.modules.apartment.repository.ApartmentRepository apartments) {
        this.users = users;
        this.encoder = encoder;
        this.apartments = apartments;
    }

    @Transactional(readOnly = true)
    public PageResponse<ManagedUserResponse> list(String q, String role, String status, int page, int size, String sort) {
        if (page < 0 || size < 1 || size > 100) throw invalid("page", "Trang phải từ 0; số bản ghi mỗi trang từ 1 đến 100");
        if (q.length() > 120) throw invalid("q", "Tìm kiếm tối đa 120 ký tự");
        Role filterRole = null;
        if (!role.isEmpty()) {
            try { filterRole = Role.valueOf(role); }
            catch (IllegalArgumentException error) { throw invalid("role", "Vai trò phải là ADMIN, STAFF, OWNER hoặc RESIDENT"); }
        }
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
        return PageResponse.from(users.search(pattern, filterRole, active, PageRequest.of(page, size, sorting)).map(ManagedUserResponse::from));
    }

    @Transactional
    public ManagedUserResponse create(SessionUser actor, CreateUserRequest body) {
        authorizeWrite(actor);
        if (body.password().getBytes(StandardCharsets.UTF_8).length > 72) throw invalid("password", "Mật khẩu tối đa 72 byte UTF-8");
        if (users.existsByUsername(body.username())) {
            throw new UserManagementException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "Tên đăng nhập đã được sử dụng", Map.of("username", "Tên đăng nhập đã được sử dụng"));
        }
        var user = new UserAccount(body.username(), encoder.encode(body.password()), body.fullName(), body.role());
        return ManagedUserResponse.from(users.saveAndFlush(user));
    }

    @Transactional
    public ManagedUserResponse updateContact(SessionUser actor, Long id, UpdateProfileRequest body) {
        authorizeWrite(actor);
        var user = target(id);
        user.updateContact(body.fullName(), body.email(), body.phone());
        return ManagedUserResponse.from(users.saveAndFlush(user));
    }

    @Transactional
    public ManagedUserResponse changeRole(SessionUser actor, Long id, Role role) {
        authorizeWrite(actor);
        var user = target(id);
        if (role != Role.ADMIN) protectLastAdmin(user);
        if (role != Role.OWNER && apartments.existsByOwnerId(id)) {
            throw new UserManagementException(HttpStatus.CONFLICT, "OWNER_HAS_APARTMENTS", "Tài khoản đang là chủ hộ của căn hộ, không thể đổi sang vai trò khác", Map.of());
        }
        user.changeRole(role);
        return ManagedUserResponse.from(users.saveAndFlush(user));
    }

    @Transactional
    public ManagedUserResponse changeStatus(SessionUser actor, Long id, boolean active) {
        authorizeWrite(actor);
        var user = target(id);
        if (!active) protectLastAdmin(user);
        user.changeActive(active);
        return ManagedUserResponse.from(users.saveAndFlush(user));
    }

    private void authorizeWrite(SessionUser actor) {
        // All management writers take the same permanent lock before reading the invariant.
        // Then lock and recheck the caller so a request already in flight cannot retain revoked rights.
        users.lockAccountManagement();
        var current = users.findLockedById(actor.id()).orElseThrow(UserManagementService::expired);
        if (!current.isActive() || current.getAuthVersion() != actor.authVersion()) throw expired();
        if (current.getRole() != Role.ADMIN) throw new UserManagementException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Chỉ quản trị viên được quản lý tài khoản", Map.of());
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
