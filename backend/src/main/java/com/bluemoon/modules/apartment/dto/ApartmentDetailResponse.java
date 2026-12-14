package com.bluemoon.modules.apartment.dto;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.resident.dto.ResidentResponse;
import com.bluemoon.modules.resident.entity.Resident;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ApartmentDetailResponse(
        String id,
        String code,
        int floor,
        String area,
        boolean occupied,
        String occupancyStatus,
        HouseholdDetail household,
        Instant createdAt,
        Instant updatedAt) {

    public record HouseholdDetail(
            String id,
            boolean active,
            LocalDate moveInDate,
            LocalDate moveOutDate,
            int memberCount,
            String note,
            ApartmentResponse.RepresentativeSummary representative,
            List<ResidentResponse> members) {}

    public static ApartmentDetailResponse from(
            Apartment apartment,
            Household household,
            Resident representative,
            List<ResidentResponse> members) {
        HouseholdDetail detail = toHouseholdDetail(household, representative, members);
        boolean isOccupied = detail != null;
        return new ApartmentDetailResponse(
                apartment.getId().toString(),
                apartment.getCode(),
                apartment.getFloor(),
                apartment.getArea().toPlainString(),
                isOccupied,
                isOccupied ? "OCCUPIED" : "VACANT",
                detail,
                apartment.getCreatedAt(),
                apartment.getUpdatedAt()
        );
    }

    private static HouseholdDetail toHouseholdDetail(Household household, Resident representative, List<ResidentResponse> members) {
        if (!ApartmentResponse.isResiding(household)) {
            return null;
        }
        return new HouseholdDetail(
                household.getId().toString(),
                true,
                household.getMoveInDate(),
                household.getMoveOutDate(),
                members.size(),
                household.getNote(),
                representative == null ? null : new ApartmentResponse.RepresentativeSummary(
                        representative.getId().toString(),
                        representative.getFullName(),
                        representative.getPhone(),
                        representative.getIdentityNumber()
                ),
                members
        );
    }
}
