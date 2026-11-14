package com.bluemoon.modules.apartment.dto;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.apartment.entity.ApartmentStatus;
import java.time.Instant;

public record ApartmentResponse(String id, String code, int floor, String area, String status,
        String payerName, String payerPhone, String payerAddress, boolean billingReady, Instant createdAt, Instant updatedAt, OwnerResponse owner) {
    public record OwnerResponse(String id, String username, String fullName, String phone, boolean active) {}
    public static ApartmentResponse from(Apartment apartment) {
        return new ApartmentResponse(apartment.getId().toString(), apartment.getCode(), apartment.getFloor(),
                apartment.getArea().toPlainString(), apartment.getStatus().name(), apartment.getPayerName(), apartment.getPayerPhone(),
                apartment.getPayerAddress(), apartment.getStatus() == ApartmentStatus.ACTIVE && apartment.getPayerName() != null
                && apartment.getPayerPhone() != null, apartment.getCreatedAt(), apartment.getUpdatedAt(),
                apartment.getOwner() == null ? null : new OwnerResponse(apartment.getOwner().getId().toString(),
                        apartment.getOwner().getUsername(), apartment.getOwner().getFullName(), apartment.getOwner().getPhone(), apartment.getOwner().isActive()));
    }
}
