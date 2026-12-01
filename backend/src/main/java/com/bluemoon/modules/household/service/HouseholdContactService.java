package com.bluemoon.modules.household.service;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.entity.HouseholdStatus;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.entity.ResidentStatus;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HouseholdContactService {
    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final UserRepository users;

    public HouseholdContactService(HouseholdRepository households, ResidentRepository residents, UserRepository users) {
        this.households = households;
        this.residents = residents;
        this.users = users;
    }

    // Always lock/recheck the account and household before authorizing contact writes.
    public Household lockOwnHousehold(SessionUser actor) {
        var account = users.findLockedById(actor.id()).orElseThrow(HouseholdContactService::notFound);
        if (!account.isActive() || account.getAuthVersion() != actor.authVersion()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Vui lòng đăng nhập lại", Map.of());
        }
        if (account.getRole() != Role.RESIDENT) throw notFound();
        var household = households.findLockedByUserId(actor.id()).orElseThrow(HouseholdContactService::notFound);
        if (household.getStatus() != HouseholdStatus.ACTIVE) throw notFound();
        head(household);
        return household;
    }

    public Resident head(Household household) {
        return residents.findHeadByHouseholdId(household.getId()).orElseThrow(() ->
            new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_HEAD_REQUIRED", "Hộ chưa có chủ hộ hợp lệ", Map.of()));
    }

    @Transactional(readOnly = true)
    public List<MemberContact> readOwn(SessionUser actor) {
        var household = households.findByUserId(actor.id()).orElseThrow(HouseholdContactService::notFound);
        if (actor.role() != Role.RESIDENT || household.getStatus() != HouseholdStatus.ACTIVE) throw notFound();
        head(household);
        return residents.findCurrentMembersByHouseholdId(household.getId()).stream().map(MemberContact::from).toList();
    }

    @Transactional
    public com.bluemoon.modules.household.dto.HouseholdDetailResponse readOwnHousehold(SessionUser actor) {
        var household = lockOwnHousehold(actor);
        return com.bluemoon.modules.household.dto.HouseholdDetailResponse.from(household,
                residents.findCurrentMembersByHouseholdId(household.getId()));
    }

    @Transactional
    public MemberContact updatePhone(SessionUser actor, Long residentId, String phone) {
        var household = lockOwnHousehold(actor);
        var member = residents.findLockedById(residentId).orElseThrow(HouseholdContactService::notFound);
        if (member.getHousehold() == null || !member.getHousehold().getId().equals(household.getId())
                || member.getStatus() == ResidentStatus.MOVED_OUT) throw notFound();
        member.changePhone(phone);
        return MemberContact.from(residents.saveAndFlush(member));
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "HOUSEHOLD_CONTACT_NOT_FOUND", "Không tìm thấy thông tin liên hệ trong hộ của bạn", Map.of());
    }

    public record MemberContact(String id, String fullName, String relationship, String phone) {
        static MemberContact from(Resident resident) {
            return new MemberContact(resident.getId().toString(), resident.getFullName(), resident.getRelationship(), resident.getPhone());
        }
    }
}
