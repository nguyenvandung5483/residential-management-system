package com.bluemoon.modules.user.service;

import com.bluemoon.modules.user.dto.ProfileResponse;
import com.bluemoon.modules.user.dto.UpdateProfileRequest;
import com.bluemoon.security.SessionUser;
import java.time.Instant;
import com.bluemoon.modules.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.household.service.HouseholdContactService;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.common.exception.BusinessException;
import org.springframework.http.HttpStatus;
import java.util.Map;
import java.util.Objects;

@Service
public class ProfileService {
    private final UserRepository users;
    private final HouseholdRepository households;
    private final HouseholdContactService contacts;
    public ProfileService(UserRepository users, HouseholdRepository households, HouseholdContactService contacts) {
        this.users = users;
        this.households = households;
        this.contacts = contacts;
    }

    @Transactional(readOnly = true)
    public Optional<ProfileResponse> readOwnProfile(Long authenticatedUserId) {
        return users.findById(authenticatedUserId).map(this::response);
    }

    private ProfileResponse response(UserAccount account) {
        if (account.getRole() != Role.RESIDENT) return ProfileResponse.from(account);
        var head = households.findActiveByUserId(account.getId()).map(contacts::head).orElse(null);
        return new ProfileResponse(account.getId().toString(), account.getUsername(),
                head == null ? account.getFullName() : head.getFullName(), account.getEmail(),
                head == null ? null : head.getPhone(), account.getRole().name(), account.getCreatedAt(),
                head != null && head.getUpdatedAt().isAfter(account.getUpdatedAt()) ? head.getUpdatedAt() : account.getUpdatedAt());
    }

    @Transactional
    public Optional<ProfileResponse> updateOwnProfile(SessionUser user, UpdateProfileRequest body) {
        var account = users.findLockedById(user.id()).orElse(null);
        if (account == null || !account.isActive() || account.getAuthVersion() != user.authVersion()) return Optional.empty();
        if (account.getRole() == Role.RESIDENT) {
            var household = contacts.lockOwnHousehold(user);
            var head = contacts.head(household);
            if (!Objects.equals(body.fullName(), head.getFullName())) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "RESIDENT_APPROVAL_REQUIRED",
                        "Thay đổi họ tên cần được Ban quản trị xét duyệt", Map.of("fullName", "Không được sửa trực tiếp họ tên"));
            }
            head.updatePhone(body.phone());
            account.updateContact(account.getFullName(), body.email(), null);
            users.flush();
            return Optional.of(response(account));
        }
        if (account.getRole() != Role.ADMIN && account.getRole() != Role.STAFF && body.phone() != null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Số điện thoại cư dân thuộc hồ sơ nhân khẩu", Map.of("phone", "Không lưu số điện thoại cư dân tại tài khoản"));
        }
        int updated = users.updateOwnProfile(user.id(), user.authVersion(), body.fullName(), body.email(), body.phone(), Instant.now());
        return updated == 1 ? users.findById(user.id()).map(ProfileResponse::from) : Optional.empty();
    }
}
