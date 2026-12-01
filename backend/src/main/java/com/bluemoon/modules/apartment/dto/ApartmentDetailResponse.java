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
            String code,
            String status,
            LocalDate moveInDate,
            String note,
            long memberCount,
            ApartmentResponse.RepresentativeSummary representative,
            List<ResidentResponse> members) {}

    public static ApartmentDetailResponse from(Apartment apartment, Household household, List<Resident> memberEntities) {
        ApartmentResponse base = ApartmentResponse.from(apartment, household, memberEntities.size());
        HouseholdDetail householdDetail = !base.occupied() ? null : new HouseholdDetail(
                base.household().id(),
                base.household().code(),
                base.household().status(),
                base.household().moveInDate(),
                household.getNote(),
                memberEntities.size(),
                base.household().representative(),
                memberEntities.stream().map(ResidentResponse::from).toList()
        );
        return new ApartmentDetailResponse(
                base.id(),
                base.code(),
                base.floor(),
                base.area(),
                base.occupied(),
                base.occupancyStatus(),
                householdDetail,
                base.createdAt(),
                base.updatedAt()
        );
    }
}
