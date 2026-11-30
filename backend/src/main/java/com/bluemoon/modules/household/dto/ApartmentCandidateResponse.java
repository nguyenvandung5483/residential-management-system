package com.bluemoon.modules.household.dto;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.user.entity.UserAccount;

public record ApartmentCandidateResponse(
        String id,
        String code,
        int floor,
        String area,
        OwnerSuggestion owner) {

    public record OwnerSuggestion(String id, String username, String fullName, String phone, String email) {}

    public static ApartmentCandidateResponse from(Apartment apartment) {
        UserAccount owner = apartment.getOwner();
        return new ApartmentCandidateResponse(
                apartment.getId().toString(),
                apartment.getCode(),
                apartment.getFloor(),
                apartment.getArea().toPlainString(),
                owner == null ? null : new OwnerSuggestion(
                        owner.getId().toString(),
                        owner.getUsername(),
                        owner.getFullName(),
                        owner.getPhone(),
                        owner.getEmail()
                )
        );
    }
}
