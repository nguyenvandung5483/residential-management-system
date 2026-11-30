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
        String status,
        String payerName,
        String payerPhone,
        String payerAddress,
        boolean billingReady,
        boolean occupied,
        HouseholdDetail household,
        Instant createdAt,
        Instant updatedAt,
        ApartmentResponse.OwnerResponse owner) {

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
        HouseholdDetail householdDetail = household == null ? null : new HouseholdDetail(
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
                base.status(),
                base.payerName(),
                base.payerPhone(),
                base.payerAddress(),
                base.billingReady(),
                base.occupied(),
                householdDetail,
                base.createdAt(),
                base.updatedAt(),
                base.owner()
        );
    }
}
