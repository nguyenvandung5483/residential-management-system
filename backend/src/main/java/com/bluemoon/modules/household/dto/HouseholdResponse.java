package com.bluemoon.modules.household.dto;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.user.entity.UserAccount;
import java.time.Instant;
import java.time.LocalDate;

public record HouseholdResponse(
        String id,
        ApartmentSummary apartment,
        AccountSummary account,
        LocalDate moveInDate,
        LocalDate moveOutDate,
        boolean active,
        int memberCount,
        String note,
        RepresentativeSummary representative,
        Instant createdAt,
        Instant updatedAt) {

    public record ApartmentSummary(String id, String code, int floor, String area) {}
    public record AccountSummary(String id, String username, String fullName, String email, boolean active) {}
    public record RepresentativeSummary(String id, String fullName, String phone, String identityNumber) {}

    public static HouseholdResponse from(Household household, Resident rep, int memberCount) {
        Apartment apt = household.getApartment();
        UserAccount user = household.getUser();
        return new HouseholdResponse(
                household.getId().toString(),
                new ApartmentSummary(apt.getId().toString(), apt.getCode(), apt.getFloor(), apt.getArea().toPlainString()),
                user == null ? null : new AccountSummary(
                        user.getId().toString(), user.getUsername(), user.getFullName(), user.getEmail(), user.isActive()),
                household.getMoveInDate(),
                household.getMoveOutDate(),
                household.isResiding(),
                memberCount,
                household.getNote(),
                rep == null ? null : new RepresentativeSummary(
                        rep.getId().toString(), rep.getFullName(), rep.getPhone(), rep.getIdentityNumber()),
                household.getCreatedAt(),
                household.getUpdatedAt()
        );
    }
}
