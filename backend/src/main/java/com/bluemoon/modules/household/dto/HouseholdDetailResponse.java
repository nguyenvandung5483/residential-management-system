package com.bluemoon.modules.household.dto;

import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.resident.dto.ResidentResponse;
import com.bluemoon.modules.resident.entity.Resident;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record HouseholdDetailResponse(
        String id,
        String code,
        String status,
        LocalDate moveInDate,
        String note,
        HouseholdResponse.ApartmentSummary apartment,
        HouseholdResponse.RepresentativeSummary representative,
        long memberCount,
        List<ResidentResponse> members,
        Instant createdAt,
        Instant updatedAt) {

    public static HouseholdDetailResponse from(Household household, List<Resident> memberEntities) {
        var summary = HouseholdResponse.from(household, memberEntities.size());
        var members = memberEntities.stream().map(ResidentResponse::from).toList();
        return new HouseholdDetailResponse(
                summary.id(),
                summary.code(),
                summary.status(),
                summary.moveInDate(),
                summary.note(),
                summary.apartment(),
                summary.representative(),
                summary.memberCount(),
                members,
                summary.createdAt(),
                summary.updatedAt()
        );
    }
}
