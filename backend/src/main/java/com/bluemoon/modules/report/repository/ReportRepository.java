package com.bluemoon.modules.report.repository;

import com.bluemoon.modules.invoice.statistics.InvoiceStatisticsResponse;
import com.bluemoon.modules.report.dto.DashboardResponse;
import com.bluemoon.modules.report.dto.DonationReportResponse;
import com.bluemoon.modules.report.dto.ResidencyReportResponse;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ReportRepository {
    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final JdbcTemplate jdbc;

    public ReportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public DonationReportResponse donationReport(
            LocalDate fromDate,
            LocalDate toDate,
            Instant paidFrom,
            Instant paidToExclusive,
            String status) {
        StringBuilder summarySql = new StringBuilder("""
                SELECT COALESCE(SUM(r.amount), 0) AS total_amount,
                       COUNT(DISTINCT r.household_id) AS distinct_household_count,
                       COUNT(r.id) AS donation_count
                FROM receipts r
                JOIN donation_campaigns dc ON dc.id = r.donation_campaign_id
                WHERE r.receipt_type = 'DONATION'
                """);
        List<Object> summaryParams = new ArrayList<>();
        if (status != null) {
            summarySql.append(" AND dc.status = ?");
            summaryParams.add(status);
        }
        if (paidFrom != null) {
            summarySql.append(" AND r.paid_at >= ?");
            summaryParams.add(Timestamp.from(paidFrom));
        }
        if (paidToExclusive != null) {
            summarySql.append(" AND r.paid_at < ?");
            summaryParams.add(Timestamp.from(paidToExclusive));
        }
        var summary = jdbc.queryForMap(summarySql.toString(), summaryParams.toArray());

        StringBuilder campaignSql = new StringBuilder("""
                SELECT dc.id, dc.code, dc.name, dc.starts_on, dc.ends_on, dc.status,
                       COALESCE(SUM(r.amount), 0) AS total_amount,
                       COUNT(DISTINCT r.household_id) AS distinct_household_count,
                       COUNT(r.id) AS donation_count
                FROM donation_campaigns dc
                LEFT JOIN receipts r
                       ON r.donation_campaign_id = dc.id
                      AND r.receipt_type = 'DONATION'
                """);
        List<Object> campaignParams = new ArrayList<>();
        if (paidFrom != null) {
            campaignSql.append(" AND r.paid_at >= ?");
            campaignParams.add(Timestamp.from(paidFrom));
        }
        if (paidToExclusive != null) {
            campaignSql.append(" AND r.paid_at < ?");
            campaignParams.add(Timestamp.from(paidToExclusive));
        }
        campaignSql.append(" WHERE 1=1");
        if (status != null) {
            campaignSql.append(" AND dc.status = ?");
            campaignParams.add(status);
        }
        campaignSql.append("""
                 GROUP BY dc.id, dc.code, dc.name, dc.starts_on, dc.ends_on, dc.status
                 ORDER BY dc.starts_on DESC, dc.id DESC
                """);

        List<DonationReportResponse.CampaignRow> campaigns = jdbc.query(
                campaignSql.toString(),
                (rs, rowNum) -> new DonationReportResponse.CampaignRow(
                        rs.getString("id"),
                        rs.getString("code"),
                        rs.getString("name"),
                        rs.getObject("starts_on", LocalDate.class),
                        rs.getObject("ends_on", LocalDate.class),
                        rs.getString("status"),
                        asAmount(rs.getBigDecimal("total_amount")),
                        rs.getLong("distinct_household_count"),
                        rs.getLong("donation_count")),
                campaignParams.toArray());

        return new DonationReportResponse(
                fromDate,
                toDate,
                status,
                asAmount(summary.get("total_amount")),
                asCount(summary.get("distinct_household_count")),
                asCount(summary.get("donation_count")),
                campaigns.size(),
                campaigns);
    }

    public ResidencyReportResponse residencyReport(LocalDate asOfDate, LocalDate fromDate, LocalDate toDate) {
        var apartments = apartmentsSummary();
        long residingHouseholds = countResidingHouseholds();
        long activeResidents = countActiveResidents();
        var registrations = registrationsSummary(asOfDate);
        var events = eventsSummary(fromDate, toDate);
        var recentEvents = recentEvents(fromDate, toDate, 50);
        return new ResidencyReportResponse(
                asOfDate,
                fromDate,
                toDate,
                apartments,
                residingHouseholds,
                activeResidents,
                registrations,
                events,
                recentEvents);
    }

    public DashboardResponse.ManagementOverview managementOverview(LocalDate today) {
        long pendingRequests = countQuery("SELECT COUNT(*) FROM residence_requests WHERE status = 'PENDING'");
        long overallOverdueCount = countQuery(
                "SELECT COUNT(*) FROM invoices i JOIN fee_periods p ON p.id = i.fee_period_id "
                        + "WHERE i.status = 'UNPAID' AND p.due_date < ?",
                today);
        long notStartedPeriods = countQuery(
                "SELECT COALESCE(SUM(status = 'OPEN' AND pricing_locked_at IS NULL), 0) FROM fee_periods");
        long openReconciliationCount = countQuery(
                "SELECT COUNT(*) FROM payment_events WHERE disposition IN "
                        + "('MISMATCH','DUPLICATE','UNMATCHED','INVALID_SIGNATURE','REVIEW','EXPIRED')");

        var apartments = apartmentsSummary();
        long residingHouseholds = countResidingHouseholds();
        long activeResidents = countActiveResidents();
        var registrations = registrationsSummary(today);
        var residency = new DashboardResponse.ResidencySnapshot(
                residingHouseholds,
                activeResidents,
                registrations.totalActive(),
                registrations.temporaryAbsence());

        var monthlyInvoicesMap = jdbc.queryForMap("""
                SELECT COALESCE(SUM(i.total_amount), 0) AS total_amount,
                       COALESCE(SUM(CASE WHEN i.status = 'PAID' THEN i.total_amount ELSE 0 END), 0) AS paid_amount,
                       COALESCE(SUM(CASE WHEN i.status = 'UNPAID' THEN i.total_amount ELSE 0 END), 0) AS unpaid_amount,
                       COALESCE(SUM(CASE WHEN i.status = 'UNPAID' AND p.due_date < ? THEN i.total_amount ELSE 0 END), 0) AS overdue_amount,
                       COUNT(i.id) AS invoice_count,
                       COALESCE(SUM(CASE WHEN i.status = 'PAID' THEN 1 ELSE 0 END), 0) AS paid_count,
                       COALESCE(SUM(CASE WHEN i.status = 'UNPAID' THEN 1 ELSE 0 END), 0) AS unpaid_count,
                       COALESCE(SUM(CASE WHEN i.status = 'UNPAID' AND p.due_date < ? THEN 1 ELSE 0 END), 0) AS overdue_count
                FROM fee_periods p
                LEFT JOIN invoices i ON i.fee_period_id = p.id
                WHERE p.year = ? AND p.month = ?
                """, today, today, today.getYear(), today.getMonthValue());
        var monthlyInvoices = InvoiceStatisticsResponse.Totals.of(
                asDecimal(monthlyInvoicesMap.get("total_amount")),
                asDecimal(monthlyInvoicesMap.get("paid_amount")),
                asDecimal(monthlyInvoicesMap.get("unpaid_amount")),
                asDecimal(monthlyInvoicesMap.get("overdue_amount")),
                asCount(monthlyInvoicesMap.get("invoice_count")),
                asCount(monthlyInvoicesMap.get("paid_count")),
                asCount(monthlyInvoicesMap.get("unpaid_count")),
                asCount(monthlyInvoicesMap.get("overdue_count")));

        LocalDate monthStart = today.withDayOfMonth(1);
        Timestamp fromTs = Timestamp.from(monthStart.atStartOfDay(VIETNAM_ZONE).toInstant());
        Timestamp toTs = Timestamp.from(today.plusDays(1).atStartOfDay(VIETNAM_ZONE).toInstant());

        var monthlyCashFlowMap = jdbc.queryForMap("""
                SELECT COALESCE(SUM(amount), 0) AS total_collected,
                       COALESCE(SUM(CASE WHEN payment_method = 'CASH' THEN amount ELSE 0 END), 0) AS cash_amount,
                       COALESCE(SUM(CASE WHEN payment_method = 'QR' THEN amount ELSE 0 END), 0) AS qr_amount,
                       COUNT(*) AS receipt_count
                FROM receipts
                WHERE receipt_type = 'INVOICE' AND paid_at >= ? AND paid_at < ?
                """, fromTs, toTs);
        var monthlyCashFlow = new DashboardResponse.MonthlyCashFlow(
                monthStart,
                today,
                asAmount(monthlyCashFlowMap.get("total_collected")),
                asAmount(monthlyCashFlowMap.get("cash_amount")),
                asAmount(monthlyCashFlowMap.get("qr_amount")),
                asCount(monthlyCashFlowMap.get("receipt_count")));

        var monthlyDonationMap = jdbc.queryForMap("""
                SELECT COALESCE(SUM(amount), 0) AS total_amount,
                       COUNT(DISTINCT household_id) AS distinct_household_count,
                       COUNT(*) AS donation_count
                FROM receipts
                WHERE receipt_type = 'DONATION' AND paid_at >= ? AND paid_at < ?
                """, fromTs, toTs);
        long openCampaignCount = countQuery(
                "SELECT COUNT(*) FROM donation_campaigns WHERE status = 'OPEN' AND starts_on <= ? AND ends_on >= ?",
                today, today);
        var monthlyDonations = new DashboardResponse.MonthlyDonations(
                asAmount(monthlyDonationMap.get("total_amount")),
                asCount(monthlyDonationMap.get("distinct_household_count")),
                asCount(monthlyDonationMap.get("donation_count")),
                openCampaignCount);

        var recentEvents = recentEvents(null, null, 5);
        return new DashboardResponse.ManagementOverview(
                pendingRequests,
                overallOverdueCount,
                notStartedPeriods,
                openReconciliationCount,
                apartments,
                residency,
                monthlyInvoices,
                monthlyCashFlow,
                monthlyDonations,
                recentEvents);
    }

    public DashboardResponse.ResidentOverview residentOverview(Long userId, LocalDate today) {
        var householdRows = jdbc.queryForList(
                "SELECT h.id, a.code, h.move_in_date FROM households h "
                        + "JOIN apartments a ON a.id = h.apartment_id "
                        + "WHERE h.user_id = ? AND h.move_out_date IS NULL LIMIT 1",
                userId);
        boolean hasActiveHousehold = !householdRows.isEmpty();
        String householdId = null;
        String apartmentCode = null;
        LocalDate moveInDate = null;
        long activeMemberCount = 0L;
        long activeRegistrationCount = 0L;
        if (hasActiveHousehold) {
            Map<String, Object> hh = householdRows.get(0);
            long hhId = ((Number) hh.get("id")).longValue();
            householdId = Long.toString(hhId);
            apartmentCode = (String) hh.get("code");
            Object moveInObj = hh.get("move_in_date");
            if (moveInObj instanceof java.sql.Date sqlDate) {
                moveInDate = sqlDate.toLocalDate();
            } else if (moveInObj instanceof LocalDate ld) {
                moveInDate = ld;
            }
            activeMemberCount = countQuery(
                    "SELECT COUNT(*) FROM residents WHERE household_id = ? AND active = TRUE", hhId);
            activeRegistrationCount = countQuery(
                    "SELECT COUNT(*) FROM residence_registrations rr "
                            + "JOIN residents r ON r.id = rr.resident_id "
                            + "WHERE rr.household_id = ? AND r.active = TRUE AND rr.status = 'ACTIVE' "
                            + "AND rr.start_date <= ? AND (rr.end_date IS NULL OR rr.end_date >= ?)",
                    hhId, today, today);
        }

        long pendingRequestCount = countQuery(
                "SELECT COUNT(*) FROM residence_requests WHERE requested_by = ? AND status = 'PENDING'",
                userId);

        var unpaidMap = jdbc.queryForMap("""
                SELECT COUNT(i.id) AS unpaid_count,
                       COALESCE(SUM(i.total_amount), 0) AS unpaid_amount,
                       COALESCE(SUM(CASE WHEN p.due_date < ? THEN 1 ELSE 0 END), 0) AS overdue_count,
                       COALESCE(SUM(CASE WHEN p.due_date < ? THEN i.total_amount ELSE 0 END), 0) AS overdue_amount
                FROM invoices i
                JOIN fee_periods p ON p.id = i.fee_period_id
                WHERE i.responsible_user_id = ? AND i.status = 'UNPAID'
                """, today, today, userId);

        long openCampaignCount = countQuery(
                "SELECT COUNT(*) FROM donation_campaigns WHERE status = 'OPEN' AND starts_on <= ? AND ends_on >= ?",
                today, today);

        List<DashboardResponse.RecentReceiptRow> recentReceipts = jdbc.query("""
                SELECT id, receipt_code, receipt_type, payment_method, title_snapshot, amount, paid_at
                FROM receipts
                WHERE payer_user_id = ?
                ORDER BY paid_at DESC, id DESC
                LIMIT 5
                """, (rs, rowNum) -> new DashboardResponse.RecentReceiptRow(
                rs.getString("id"),
                rs.getString("receipt_code"),
                rs.getString("receipt_type"),
                rs.getString("payment_method"),
                rs.getString("title_snapshot"),
                asAmount(rs.getBigDecimal("amount")),
                rs.getTimestamp("paid_at").toInstant()), userId);

        return new DashboardResponse.ResidentOverview(
                hasActiveHousehold,
                householdId,
                apartmentCode,
                moveInDate,
                activeMemberCount,
                activeRegistrationCount,
                pendingRequestCount,
                asCount(unpaidMap.get("unpaid_count")),
                asAmount(unpaidMap.get("unpaid_amount")),
                asCount(unpaidMap.get("overdue_count")),
                asAmount(unpaidMap.get("overdue_amount")),
                openCampaignCount,
                recentReceipts);
    }

    private ResidencyReportResponse.ApartmentsSummary apartmentsSummary() {
        var row = jdbc.queryForMap("""
                SELECT COUNT(*) AS total_apartments,
                       COALESCE(SUM(CASE WHEN h.id IS NOT NULL THEN 1 ELSE 0 END), 0) AS occupied_apartments
                FROM apartments a
                LEFT JOIN households h ON h.apartment_id = a.id AND h.move_out_date IS NULL
                """);
        long total = asCount(row.get("total_apartments"));
        long occupied = asCount(row.get("occupied_apartments"));
        return new ResidencyReportResponse.ApartmentsSummary(total, occupied, Math.max(0L, total - occupied));
    }

    private long countResidingHouseholds() {
        return countQuery("SELECT COUNT(*) FROM households WHERE move_out_date IS NULL");
    }

    private long countActiveResidents() {
        return countQuery(
                "SELECT COUNT(*) FROM residents r JOIN households h ON h.id = r.household_id "
                        + "WHERE r.active = TRUE AND h.move_out_date IS NULL");
    }

    private ResidencyReportResponse.RegistrationsSummary registrationsSummary(LocalDate asOfDate) {
        long perm = countQuery("""
                SELECT COUNT(DISTINCT r.id)
                FROM residents r
                JOIN households h ON h.id = r.household_id
                WHERE r.active = TRUE
                  AND h.move_out_date IS NULL
                  AND (
                    EXISTS (
                      SELECT 1
                      FROM residence_registrations pr
                      WHERE pr.resident_id = r.id
                        AND pr.registration_type = 'PERMANENT_RESIDENCE'
                        AND pr.status = 'ACTIVE'
                        AND pr.start_date <= ?
                        AND (pr.end_date IS NULL OR pr.end_date >= ?)
                    )
                    OR NOT EXISTS (
                      SELECT 1
                      FROM residence_registrations tr
                      WHERE tr.resident_id = r.id
                        AND tr.registration_type = 'TEMPORARY_RESIDENCE'
                        AND tr.status = 'ACTIVE'
                        AND tr.start_date <= ?
                        AND (tr.end_date IS NULL OR tr.end_date >= ?)
                    )
                  )
                """, asOfDate, asOfDate, asOfDate, asOfDate);
        var row = jdbc.queryForMap("""
                SELECT COALESCE(SUM(CASE WHEN rr.registration_type = 'TEMPORARY_RESIDENCE' THEN 1 ELSE 0 END), 0) AS temp_res_count,
                       COALESCE(SUM(CASE WHEN rr.registration_type = 'TEMPORARY_ABSENCE' THEN 1 ELSE 0 END), 0) AS temp_abs_count
                FROM residence_registrations rr
                JOIN residents r ON r.id = rr.resident_id
                JOIN households h ON h.id = rr.household_id
                WHERE rr.status = 'ACTIVE'
                  AND r.active = TRUE
                  AND h.move_out_date IS NULL
                  AND rr.start_date <= ?
                  AND (rr.end_date IS NULL OR rr.end_date >= ?)
                """, asOfDate, asOfDate);
        long tempRes = asCount(row.get("temp_res_count"));
        long tempAbs = asCount(row.get("temp_abs_count"));
        return new ResidencyReportResponse.RegistrationsSummary(perm, tempRes, tempAbs, perm + tempRes + tempAbs);
    }

    private ResidencyReportResponse.EventsSummary eventsSummary(LocalDate fromDate, LocalDate toDate) {
        Map<String, Long> counts = new LinkedHashMap<>();
        jdbc.query("""
                SELECT event_type, COUNT(*) AS cnt
                FROM residence_events
                WHERE effective_date >= ? AND effective_date <= ?
                GROUP BY event_type
                """, rs -> {
            counts.put(rs.getString("event_type"), rs.getLong("cnt"));
        }, fromDate, toDate);
        long moveIn = counts.getOrDefault("MOVE_IN", 0L);
        long moveOut = counts.getOrDefault("MOVE_OUT", 0L);
        long transferHousehold = counts.getOrDefault("TRANSFER_HOUSEHOLD", 0L);
        long transferApartment = counts.getOrDefault("TRANSFER_APARTMENT", 0L);
        long updateInfo = counts.getOrDefault("UPDATE", 0L);
        long changeRepresentative = counts.getOrDefault("CHANGE_REPRESENTATIVE", 0L);
        long registerResidence = counts.getOrDefault("REGISTER_RESIDENCE", 0L);
        long endRegistration = counts.getOrDefault("END_REGISTRATION", 0L);
        long total = moveIn + moveOut + transferHousehold + transferApartment
                + updateInfo + changeRepresentative + registerResidence + endRegistration;
        return new ResidencyReportResponse.EventsSummary(
                total,
                moveIn,
                moveOut,
                transferHousehold,
                transferApartment,
                updateInfo,
                changeRepresentative,
                registerResidence,
                endRegistration);
    }

    private List<ResidencyReportResponse.RecentEventRow> recentEvents(LocalDate fromDate, LocalDate toDate, int limit) {
        StringBuilder sql = new StringBuilder("""
                SELECT e.id, e.event_type, e.effective_date, e.reason,
                       COALESCE(a.code, '') AS apartment_code,
                       COALESCE(r.full_name, '') AS resident_name,
                       e.recorded_at
                FROM residence_events e
                LEFT JOIN residents r ON r.id = e.resident_id
                LEFT JOIN households h ON h.id = e.household_id
                LEFT JOIN apartments a ON a.id = COALESCE(e.apartment_id, h.apartment_id)
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (fromDate != null) {
            sql.append(" AND e.effective_date >= ?");
            params.add(fromDate);
        }
        if (toDate != null) {
            sql.append(" AND e.effective_date <= ?");
            params.add(toDate);
        }
        sql.append(" ORDER BY e.effective_date DESC, e.id DESC LIMIT ?");
        params.add(limit);
        return jdbc.query(sql.toString(), (rs, rowNum) -> new ResidencyReportResponse.RecentEventRow(
                rs.getString("id"),
                rs.getString("event_type"),
                rs.getObject("effective_date", LocalDate.class),
                rs.getString("apartment_code"),
                rs.getString("resident_name"),
                rs.getString("reason"),
                rs.getTimestamp("recorded_at").toInstant()), params.toArray());
    }

    private long countQuery(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    private static BigDecimal asDecimal(Object value) {
        return value == null ? BigDecimal.ZERO : (BigDecimal) value;
    }

    private static String asAmount(Object value) {
        return value == null ? "0" : ((BigDecimal) value).toPlainString();
    }

    private static long asCount(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }
}
