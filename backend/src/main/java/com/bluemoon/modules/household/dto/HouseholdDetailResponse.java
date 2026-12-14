package com.bluemoon.modules.household.dto;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.resident.dto.ResidentResponse;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.user.entity.UserAccount;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record HouseholdDetailResponse(
        String id,
        HouseholdResponse.ApartmentSummary apartment,
        HouseholdResponse.AccountSummary account,
        LocalDate moveInDate,
        LocalDate moveOutDate,
        boolean active,
        int memberCount,
        String note,
        HouseholdResponse.RepresentativeSummary representative,
        List<ResidentResponse> members,
        Instant createdAt,
        Instant updatedAt) {

    public static HouseholdDetailResponse from(Household household, Resident rep, List<ResidentResponse> members) {
        Apartment apt = household.getApartment();
        UserAccount user = household.getUser();
        int activeMemberCount = (int) members.stream().filter(ResidentResponse::active).count();
        return new HouseholdDetailResponse(
                household.getId().toString(),
                new HouseholdResponse.ApartmentSummary(apt.getId().toString(), apt.getCode(), apt.getFloor(), apt.getArea().toPlainString()),
                user == null ? null : new HouseholdResponse.AccountSummary(
                        user.getId().toString(), user.getUsername(), user.getFullName(), user.getEmail(), user.isActive()),
                household.getMoveInDate(),
                household.getMoveOutDate(),
                household.isResiding(),
                household.isResiding() ? activeMemberCount : members.size(),
                household.getNote(),
                rep == null ? null : new HouseholdResponse.RepresentativeSummary(
                        rep.getId().toString(), rep.getFullName(), rep.getPhone(), rep.getIdentityNumber()),
                members,
                household.getCreatedAt(),
                household.getUpdatedAt()
        );
    }
}
