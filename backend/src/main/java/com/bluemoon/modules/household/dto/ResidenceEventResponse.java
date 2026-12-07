package com.bluemoon.modules.household.dto;

import java.time.Instant;
import java.time.LocalDate;

public record ResidenceEventResponse(
        String id,
        String residentId,
        String residentName,
        String householdId,
        String apartmentId,
        String apartmentCode,
        String eventType,
        LocalDate effectiveDate,
        String reason,
        String beforeSnapshot,
        String afterSnapshot,
        String recordedById,
        String recordedByName,
        Instant recordedAt,
        Instant effectiveAt) {
}
