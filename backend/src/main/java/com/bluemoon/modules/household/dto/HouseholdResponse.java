package com.bluemoon.modules.household.dto;

import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.resident.entity.Resident;
import java.time.Instant;
import java.time.LocalDate;

public record HouseholdResponse(
        String id,
        String code,
        String status,
        LocalDate moveInDate,
        String note,
        ApartmentSummary apartment,
        RepresentativeSummary representative,
        long memberCount,
        Instant createdAt,
        Instant updatedAt) {

    public record ApartmentSummary(String id, String code, int floor, String status) {}
    public record RepresentativeSummary(String id, String fullName, String phone, String nationalId) {}

    public static HouseholdResponse from(Household household, long memberCount) {
        var apt = household.getApartment();
        Resident rep = household.getRepresentative();
        return new HouseholdResponse(
                household.getId().toString(),
                household.getCode(),
                household.getStatus().name(),
                household.getMoveInDate(),
                household.getNote(),
                apt == null ? null : new ApartmentSummary(apt.getId().toString(), apt.getCode(), apt.getFloor(), apt.getStatus().name()),
                rep == null ? null : new RepresentativeSummary(rep.getId().toString(), rep.getFullName(), rep.getPhone(), rep.getNationalId()),
                memberCount,
                household.getCreatedAt(),
                household.getUpdatedAt()
        );
    }
}
