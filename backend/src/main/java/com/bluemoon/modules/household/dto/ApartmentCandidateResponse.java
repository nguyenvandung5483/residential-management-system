package com.bluemoon.modules.household.dto;

import com.bluemoon.modules.apartment.entity.Apartment;

public record ApartmentCandidateResponse(
        String id,
        String code,
        int floor,
        String area) {

    public static ApartmentCandidateResponse from(Apartment apartment) {
        return new ApartmentCandidateResponse(
                apartment.getId().toString(),
                apartment.getCode(),
                apartment.getFloor(),
                apartment.getArea().toPlainString()
        );
    }
}
