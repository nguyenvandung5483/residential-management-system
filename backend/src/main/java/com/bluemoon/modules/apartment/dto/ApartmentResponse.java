package com.bluemoon.modules.apartment.dto;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.entity.HouseholdStatus;
import java.time.Instant;
import java.time.LocalDate;

public record ApartmentResponse(
        String id,
        String code,
        int floor,
        String area,
        boolean occupied,
        String occupancyStatus,
        HouseholdSummary household,
        Instant createdAt,
        Instant updatedAt) {

    public record HouseholdSummary(
            String id,
            String code,
            String status,
            LocalDate moveInDate,
            long memberCount,
            RepresentativeSummary representative) {}

    public record RepresentativeSummary(String id, String fullName, String phone, String nationalId) {}

    public static ApartmentResponse from(Apartment apartment) {
        return from(apartment, null, 0L);
    }

    public static boolean isCurrentOccupancy(Household household) {
        return household != null && household.getStatus() == HouseholdStatus.ACTIVE;
    }

    public static ApartmentResponse from(Apartment apartment, Household household, long memberCount) {
        boolean isOccupied = isCurrentOccupancy(household);
        HouseholdSummary householdSummary = !isOccupied ? null : new HouseholdSummary(
                household.getId().toString(),
                household.getCode(),
                household.getStatus().name(),
                household.getMoveInDate(),
                memberCount,
                household.getRepresentative() == null ? null : new RepresentativeSummary(
                        household.getRepresentative().getId().toString(),
                        household.getRepresentative().getFullName(),
                        household.getRepresentative().getPhone(),
                        household.getRepresentative().getNationalId()
                )
        );
        return new ApartmentResponse(
                apartment.getId().toString(),
                apartment.getCode(),
                apartment.getFloor(),
                apartment.getArea().toPlainString(),
                isOccupied,
                isOccupied ? "OCCUPIED" : "VACANT",
                householdSummary,
                apartment.getCreatedAt(),
                apartment.getUpdatedAt()
        );
    }
}
