package com.bluemoon.modules.resident.dto;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.resident.entity.Resident;
import java.time.Instant;
import java.time.LocalDate;

public record ResidentResponse(
        String id,
        String householdId,
        String apartmentId,
        String apartmentCode,
        LocalDate householdMoveInDate,
        LocalDate householdMoveOutDate,
        String fullName,
        LocalDate birthDate,
        Gender gender,
        String relationship,
        boolean representative,
        String phone,
        String identityNumber,
        boolean active,
        String residenceStatus,
        String note,
        Instant createdAt,
        Instant updatedAt) {

    public static ResidentResponse from(Resident resident) {
        return from(resident, resident.isActive() ? "PERMANENT_RESIDENCE" : "MOVED_OUT");
    }

    public static ResidentResponse from(Resident resident, String residenceStatus) {
        Household household = resident.getHousehold();
        Apartment apartment = household.getApartment();
        return new ResidentResponse(
                resident.getId().toString(),
                household.getId().toString(),
                apartment.getId().toString(),
                apartment.getCode(),
                household.getMoveInDate(),
                household.getMoveOutDate(),
                resident.getFullName(),
                resident.getBirthDate(),
                resident.getGender(),
                resident.getRelationship(),
                resident.isHead(),
                resident.getPhone(),
                resident.getIdentityNumber(),
                resident.isActive(),
                residenceStatus,
                resident.getNote(),
                resident.getCreatedAt(),
                resident.getUpdatedAt()
        );
    }
}
