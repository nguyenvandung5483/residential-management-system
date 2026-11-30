package com.bluemoon.modules.resident.dto;

import com.bluemoon.modules.resident.entity.Resident;
import java.time.Instant;
import java.time.LocalDate;

public record ResidentResponse(
        String id,
        String householdId,
        String householdCode,
        String apartmentId,
        String apartmentCode,
        boolean representative,
        String fullName,
        LocalDate dateOfBirth,
        String gender,
        String relationship,
        String phone,
        String nationalId,
        String email,
        String status,
        String note,
        Instant createdAt,
        Instant updatedAt) {

    public static ResidentResponse from(Resident resident) {
        var household = resident.getHousehold();
        var apartment = household == null ? null : household.getApartment();
        boolean isRep = household != null && household.getRepresentative() != null
                && household.getRepresentative().getId().equals(resident.getId());
        return new ResidentResponse(
                resident.getId().toString(),
                household == null ? null : household.getId().toString(),
                household == null ? null : household.getCode(),
                apartment == null ? null : apartment.getId().toString(),
                apartment == null ? null : apartment.getCode(),
                isRep,
                resident.getFullName(),
                resident.getDateOfBirth(),
                resident.getGender() == null ? null : resident.getGender().name(),
                resident.getRelationship(),
                resident.getPhone(),
                resident.getNationalId(),
                resident.getEmail(),
                resident.getStatus().name(),
                resident.getNote(),
                resident.getCreatedAt(),
                resident.getUpdatedAt()
        );
    }
}
