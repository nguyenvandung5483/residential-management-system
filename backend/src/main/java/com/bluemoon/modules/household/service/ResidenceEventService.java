package com.bluemoon.modules.household.service;

import com.bluemoon.modules.household.dto.ResidenceEventResponse;
import com.bluemoon.modules.resident.entity.Resident;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ResidenceEventService {
    private static final String BASE_QUERY = """
            SELECT e.id, e.resident_id, r.full_name AS resident_name, e.household_id, e.apartment_id,
                   a.code AS apartment_code, e.event_type, e.effective_date, e.reason,
                   e.before_snapshot, e.after_snapshot, e.recorded_by, u.full_name AS recorded_by_name,
                   e.recorded_at
            FROM residence_events e
            LEFT JOIN residents r ON r.id = e.resident_id
            LEFT JOIN apartments a ON a.id = e.apartment_id
            JOIN users u ON u.id = e.recorded_by
            """;

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public ResidenceEventService(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    public void record(Long residentId, Long householdId, Long apartmentId, String eventType,
                       LocalDate effectiveDate, String reason, Object beforeSnapshot,
                       Object afterSnapshot, Long recordedBy) {
        if (residentId == null && householdId == null && apartmentId == null) {
            throw new IllegalArgumentException("At least one residence event subject is required");
        }
        if (effectiveDate == null) {
            throw new IllegalArgumentException("Residence event effective date is required");
        }
        String trimmedReason = reason == null ? "" : reason.strip();
        if (trimmedReason.isEmpty() || trimmedReason.length() > 500) {
            throw new IllegalArgumentException("Residence event reason must be between 1 and 500 characters");
        }
        jdbc.update("""
                INSERT INTO residence_events
                    (resident_id, household_id, apartment_id, event_type, effective_date, reason, before_snapshot, after_snapshot, recorded_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                residentId,
                householdId,
                apartmentId,
                eventType,
                effectiveDate,
                trimmedReason,
                serializeSnapshot(beforeSnapshot),
                serializeSnapshot(afterSnapshot),
                recordedBy);
    }

    public List<ResidenceEventResponse> listByHousehold(Long householdId) {
        return jdbc.query(
                BASE_QUERY + " WHERE e.household_id = ? ORDER BY e.effective_date DESC, e.recorded_at DESC, e.id DESC",
                (rs, rowNum) -> mapRow(rs),
                householdId);
    }

    public List<ResidenceEventResponse> listByApartment(Long apartmentId) {
        return jdbc.query(
                BASE_QUERY + " WHERE e.apartment_id = ? ORDER BY e.effective_date DESC, e.recorded_at DESC, e.id DESC",
                (rs, rowNum) -> mapRow(rs),
                apartmentId);
    }

    public List<ResidenceEventResponse> listByResident(Long residentId) {
        return jdbc.query(
                BASE_QUERY + " WHERE e.resident_id = ? ORDER BY e.effective_date DESC, e.recorded_at DESC, e.id DESC",
                (rs, rowNum) -> mapRow(rs),
                residentId);
    }

    public Map<String, Object> residentSnapshot(Resident resident) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("residentId", resident.getId());
        map.put("fullName", resident.getFullName());
        map.put("birthDate", resident.getBirthDate());
        map.put("gender", resident.getGender().name());
        map.put("relationship", resident.getRelationship());
        map.put("phone", resident.getPhone());
        map.put("identityNumber", resident.getIdentityNumber());
        map.put("active", resident.isActive());
        map.put("note", resident.getNote());
        return map;
    }

    private String serializeSnapshot(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String str) {
            return str;
        }
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize residence event snapshot", ex);
        }
    }

    private ResidenceEventResponse mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        Long residentId = rs.getObject("resident_id", Long.class);
        Long householdId = rs.getObject("household_id", Long.class);
        Long apartmentId = rs.getObject("apartment_id", Long.class);
        long recordedBy = rs.getLong("recorded_by");
        java.sql.Date effDate = rs.getDate("effective_date");
        java.sql.Timestamp recordedAtTs = rs.getTimestamp("recorded_at");
        return new ResidenceEventResponse(
                String.valueOf(rs.getLong("id")),
                residentId == null ? null : residentId.toString(),
                rs.getString("resident_name"),
                householdId == null ? null : householdId.toString(),
                apartmentId == null ? null : apartmentId.toString(),
                rs.getString("apartment_code"),
                rs.getString("event_type"),
                effDate == null ? null : effDate.toLocalDate(),
                rs.getString("reason"),
                rs.getString("before_snapshot"),
                rs.getString("after_snapshot"),
                Long.toString(recordedBy),
                rs.getString("recorded_by_name"),
                recordedAtTs == null ? Instant.now() : recordedAtTs.toInstant());
    }
}
