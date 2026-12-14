package com.bluemoon.modules.report.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ResidencyReportResponse(
        LocalDate asOfDate,
        LocalDate fromDate,
        LocalDate toDate,
        ApartmentsSummary apartments,
        long residingHouseholds,
        long activeResidents,
        RegistrationsSummary registrations,
        EventsSummary events,
        List<RecentEventRow> recentEvents
) {
    public record ApartmentsSummary(
            long total,
            long occupied,
            long vacant
    ) {}

    public record RegistrationsSummary(
            long permanentResidence,
            long temporaryResidence,
            long temporaryAbsence,
            long totalActive
    ) {}

    public record EventsSummary(
            long totalEvents,
            long moveIn,
            long moveOut,
            long transferHousehold,
            long transferApartment,
            long updateInfo,
            long changeRepresentative,
            long registerResidence,
            long endRegistration
    ) {}

    public record RecentEventRow(
            String id,
            String eventType,
            LocalDate effectiveDate,
            String apartmentCode,
            String residentName,
            String reason,
            Instant recordedAt
    ) {}
}
