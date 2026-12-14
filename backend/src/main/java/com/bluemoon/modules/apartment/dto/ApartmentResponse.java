package com.bluemoon.modules.apartment.dto;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.resident.entity.Resident;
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
            boolean active,
            LocalDate moveInDate,
            LocalDate moveOutDate,
            int memberCount,
            RepresentativeSummary representative) {}

    public record RepresentativeSummary(String id, String fullName, String phone, String identityNumber) {}

    public static ApartmentResponse from(Apartment apartment, Household household, Resident representative, int memberCount) {
        HouseholdSummary summary = toHouseholdSummary(household, representative, memberCount);
        boolean isOccupied = summary != null;
        return new ApartmentResponse(
                apartment.getId().toString(),
                apartment.getCode(),
                apartment.getFloor(),
                apartment.getArea().toPlainString(),
                isOccupied,
                isOccupied ? "OCCUPIED" : "VACANT",
                summary,
                apartment.getCreatedAt(),
                apartment.getUpdatedAt()
        );
    }

    public static boolean isResiding(Household household) {
        return household != null && household.isResiding();
    }

    private static HouseholdSummary toHouseholdSummary(Household household, Resident representative, int memberCount) {
        if (!isResiding(household)) {
            return null;
        }
        return new HouseholdSummary(
                household.getId().toString(),
                true,
                household.getMoveInDate(),
                household.getMoveOutDate(),
                memberCount,
                representative == null ? null : new RepresentativeSummary(
                        representative.getId().toString(),
                        representative.getFullName(),
                        representative.getPhone(),
                        representative.getIdentityNumber()
                )
        );
    }
}
