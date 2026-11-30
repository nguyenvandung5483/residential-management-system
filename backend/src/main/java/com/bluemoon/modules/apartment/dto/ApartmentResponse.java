package com.bluemoon.modules.apartment.dto;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.apartment.entity.ApartmentStatus;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.entity.HouseholdStatus;
import java.time.Instant;
import java.time.LocalDate;

public record ApartmentResponse(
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
        HouseholdSummary household,
        Instant createdAt,
        Instant updatedAt,
        OwnerResponse owner) {

    public record OwnerResponse(String id, String username, String fullName, String phone, boolean active) {}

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

    public static ApartmentResponse from(Apartment apartment, Household household, long memberCount) {
        boolean isOccupied = household != null && household.getStatus() == HouseholdStatus.ACTIVE;
        HouseholdSummary householdSummary = household == null ? null : new HouseholdSummary(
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
                apartment.getStatus().name(),
                apartment.getPayerName(),
                apartment.getPayerPhone(),
                apartment.getPayerAddress(),
                apartment.getStatus() == ApartmentStatus.ACTIVE && apartment.getPayerName() != null
                        && apartment.getPayerPhone() != null,
                isOccupied,
                householdSummary,
                apartment.getCreatedAt(),
                apartment.getUpdatedAt(),
                apartment.getOwner() == null ? null : new OwnerResponse(
                        apartment.getOwner().getId().toString(),
                        apartment.getOwner().getUsername(),
                        apartment.getOwner().getFullName(),
                        apartment.getOwner().getPhone(),
                        apartment.getOwner().isActive()
                )
        );
    }
}
