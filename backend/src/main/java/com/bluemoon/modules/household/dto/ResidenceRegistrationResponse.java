package com.bluemoon.modules.household.dto;

import com.bluemoon.modules.household.entity.ResidenceRegistration;
import java.time.Instant;
import java.time.LocalDate;

public record ResidenceRegistrationResponse(
        String id,
        String residentId,
        String residentName,
        String residentIdentityNumber,
        String householdId,
        String apartmentId,
        String apartmentCode,
        String registrationType,
        String status,
        String effectiveState,
        LocalDate startDate,
        LocalDate endDate,
        String addressOrDestination,
        String reason,
        String registeredById,
        String registeredByName,
        String endedById,
        String endedByName,
        Instant createdAt,
        Instant updatedAt) {

    public static ResidenceRegistrationResponse from(ResidenceRegistration registration, LocalDate asOfDate) {
        return new ResidenceRegistrationResponse(
                String.valueOf(registration.getId()),
                String.valueOf(registration.getResident().getId()),
                registration.getResident().getFullName(),
                registration.getResident().getIdentityNumber(),
                String.valueOf(registration.getHousehold().getId()),
                String.valueOf(registration.getHousehold().getApartment().getId()),
                registration.getHousehold().getApartment().getCode(),
                registration.getRegistrationType().name(),
                registration.getStatus().name(),
                registration.effectiveState(asOfDate),
                registration.getStartDate(),
                registration.getEndDate(),
                registration.getAddressOrDestination(),
                registration.getReason(),
                String.valueOf(registration.getRegisteredBy().getId()),
                registration.getRegisteredBy().getFullName(),
                registration.getEndedBy() == null ? null : String.valueOf(registration.getEndedBy().getId()),
                registration.getEndedBy() == null ? null : registration.getEndedBy().getFullName(),
                registration.getCreatedAt(),
                registration.getUpdatedAt());
    }
}
