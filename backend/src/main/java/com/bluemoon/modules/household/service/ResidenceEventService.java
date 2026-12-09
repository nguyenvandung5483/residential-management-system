package com.bluemoon.modules.household.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.household.dto.ResidenceEventResponse;
import com.bluemoon.modules.resident.entity.Resident;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResidenceEventService {
    private static final Set<String> VALID_EVENT_TYPES = Set.of(
            "MOVE_IN",
            "MOVE_OUT",
            "TRANSFER_HOUSEHOLD",
            "TRANSFER_APARTMENT",
            "UPDATE",
            "CHANGE_REPRESENTATIVE",
            "REGISTER_RESIDENCE",
            "END_REGISTRATION");
    private static final Map<String, String> SORT_COLUMNS = Map.of(
            "effectiveDate", "e.effective_date",
            "recordedAt", "e.recorded_at");

    private static final String FROM_TABLES = """
            FROM residence_events e
            LEFT JOIN residents r ON r.id = e.resident_id
            LEFT JOIN apartments a ON a.id = e.apartment_id
            JOIN users u ON u.id = e.recorded_by
            """;

    private static final String BASE_QUERY = """
            SELECT e.id, e.resident_id, r.full_name AS resident_name, e.household_id, e.apartment_id,
                   a.code AS apartment_code, e.event_type, e.effective_date, e.effective_at, e.reason,
                   e.before_snapshot, e.after_snapshot, e.recorded_by, u.full_name AS recorded_by_name,
                   e.recorded_at
            """ + FROM_TABLES;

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
                    (resident_id, household_id, apartment_id, event_type, effective_date, reason, before_snapshot, after_snapshot, recorded_by, effective_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                residentId,
                householdId,
                apartmentId,
                eventType,
                effectiveDate,
                trimmedReason,
                serializeSnapshot(beforeSnapshot),
                serializeSnapshot(afterSnapshot),
                recordedBy,
                // A change submitted for today takes effect now. Backdated dates require confirmation.
                effectiveDate.equals(LocalDate.now(com.bluemoon.modules.resident.service.ResidentValidator.VIETNAM_ZONE))
                        ? java.time.LocalDateTime.ofInstant(Instant.now(), java.time.ZoneOffset.UTC) : null);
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

    @Transactional(readOnly = true)
    public PageResponse<ResidenceEventResponse> search(
            String q,
            String eventType,
            Long householdId,
            Long apartmentId,
            Long residentId,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size,
            String sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw QueryUtils.invalid("page", "Trang từ 0; số bản ghi mỗi trang từ 1 đến 100");
        }
        String normalizedType = null;
        if (eventType != null && !eventType.isBlank()) {
            normalizedType = eventType.strip().toUpperCase(Locale.ROOT);
            if (!VALID_EVENT_TYPES.contains(normalizedType)) {
                throw QueryUtils.invalid("eventType", "Loại biến động cư trú chưa hợp lệ");
            }
        }
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw QueryUtils.invalid("toDate", "Đến ngày không được nhỏ hơn từ ngày");
        }
        String[] orderParts = (sort == null || sort.isBlank() ? "effectiveDate,desc" : sort).split(",", -1);
        if (orderParts.length != 2 || !SORT_COLUMNS.containsKey(orderParts[0])
                || (!"asc".equalsIgnoreCase(orderParts[1]) && !"desc".equalsIgnoreCase(orderParts[1]))) {
            throw QueryUtils.invalid("sort", "Thứ tự sắp xếp chưa hợp lệ");
        }
        String direction = orderParts[1].toUpperCase(Locale.ROOT);
        String sortColumn = SORT_COLUMNS.get(orderParts[0]);
        String orderByClause = " ORDER BY " + sortColumn + " " + direction
                + ("effectiveDate".equals(orderParts[0]) ? ", e.recorded_at " + direction : "")
                + ", e.id " + direction;

        String pattern = QueryUtils.toLikePattern(q, 120, "q", "Từ khóa tìm kiếm tối đa 120 ký tự", false);
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (pattern != null) {
            where.append(" ").append("""
                     AND (LOWER(COALESCE(r.full_name, '')) LIKE ? ESCAPE '!'
                     OR LOWER(COALESCE(r.identity_number, '')) LIKE ? ESCAPE '!'
                     OR LOWER(COALESCE(a.code, '')) LIKE ? ESCAPE '!'
                     OR LOWER(e.reason) LIKE ? ESCAPE '!'
                     OR LOWER(u.full_name) LIKE ? ESCAPE '!')""");
            for (int i = 0; i < 5; i++) {
                params.add(pattern);
            }
        }
        if (normalizedType != null) {
            where.append(" AND e.event_type = ?");
            params.add(normalizedType);
        }
        if (householdId != null) {
            where.append(" AND e.household_id = ?");
            params.add(householdId);
        }
        if (apartmentId != null) {
            where.append(" AND e.apartment_id = ?");
            params.add(apartmentId);
        }
        if (residentId != null) {
            where.append(" AND e.resident_id = ?");
            params.add(residentId);
        }
        if (fromDate != null) {
            where.append(" AND e.effective_date >= ?");
            params.add(fromDate);
        }
        if (toDate != null) {
            where.append(" AND e.effective_date <= ?");
            params.add(toDate);
        }

        Long totalObj = jdbc.queryForObject(
                "SELECT COUNT(*) " + FROM_TABLES + where,
                Long.class,
                params.toArray());
        long total = totalObj == null ? 0L : totalObj;
        int totalPages = total == 0 ? 0 : (int) ((total + size - 1) / size);

        List<Object> pageParams = new ArrayList<>(params);
        pageParams.add(size);
        pageParams.add((long) page * size);
        List<ResidenceEventResponse> items = jdbc.query(
                BASE_QUERY + where + orderByClause + " LIMIT ? OFFSET ?",
                (rs, rowNum) -> mapRow(rs),
                pageParams.toArray());

        return new PageResponse<>(items, page, size, total, totalPages);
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
                recordedAtTs == null ? Instant.now() : recordedAtTs.toInstant(),
                rs.getObject("effective_at", java.time.LocalDateTime.class) == null ? null
                        : rs.getObject("effective_at", java.time.LocalDateTime.class).toInstant(java.time.ZoneOffset.UTC));
    }
}
