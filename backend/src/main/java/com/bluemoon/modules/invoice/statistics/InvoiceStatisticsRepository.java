package com.bluemoon.modules.invoice.statistics;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Repository
public class InvoiceStatisticsRepository {
    private final JdbcTemplate jdbc;
    public InvoiceStatisticsRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    /** One row per period, including empty periods. No item/payment join can multiply invoice amounts. */
    public List<InvoiceStatisticsResponse.Period> aggregate(Long periodId,LocalDate today) {
        return jdbc.query("""
            SELECT p.id,p.name,p.year,p.month,p.due_date,
              COALESCE(SUM(i.total_amount),0) total_amount,
              COALESCE(SUM(CASE WHEN i.status='PAID' THEN i.total_amount ELSE 0 END),0) paid_amount,
              COALESCE(SUM(CASE WHEN i.status='UNPAID' THEN i.total_amount ELSE 0 END),0) unpaid_amount,
              COALESCE(SUM(CASE WHEN i.status='UNPAID' AND p.due_date<? THEN i.total_amount ELSE 0 END),0) overdue_amount,
              COUNT(i.id) invoice_count,
              SUM(CASE WHEN i.status='PAID' THEN 1 ELSE 0 END) paid_count,
              SUM(CASE WHEN i.status='UNPAID' THEN 1 ELSE 0 END) unpaid_count,
              SUM(CASE WHEN i.status='UNPAID' AND p.due_date<? THEN 1 ELSE 0 END) overdue_count
            FROM fee_periods p LEFT JOIN invoices i ON i.fee_period_id=p.id
            WHERE (? IS NULL OR p.id=?)
            GROUP BY p.id,p.name,p.year,p.month,p.due_date
            ORDER BY p.year DESC,p.month DESC,p.id DESC
            """,(r,n)->new InvoiceStatisticsResponse.Period(r.getString("id"),r.getString("name"),r.getInt("year"),r.getInt("month"),
                r.getObject("due_date",LocalDate.class),InvoiceStatisticsResponse.Totals.of(
                    r.getBigDecimal("total_amount"),r.getBigDecimal("paid_amount"),r.getBigDecimal("unpaid_amount"),r.getBigDecimal("overdue_amount"),
                    r.getLong("invoice_count"),r.getLong("paid_count"),r.getLong("unpaid_count"),r.getLong("overdue_count"))),today,today,periodId,periodId);
    }

    /** Cash flow collected strictly by receipt paid_at inside [paidFrom, paidToExclusive), excluding open exceptions. */
    public CashFlowReportResponse cashFlow(LocalDate fromDate, LocalDate toDate, Instant paidFrom, Instant paidToExclusive) {
        Timestamp fromTs = Timestamp.from(paidFrom);
        Timestamp toTs = Timestamp.from(paidToExclusive);
        var summary = jdbc.queryForMap("""
                SELECT COALESCE(SUM(amount), 0) AS total_collected,
                       COALESCE(SUM(CASE WHEN payment_method = 'CASH' THEN amount ELSE 0 END), 0) AS cash_amount,
                       COALESCE(SUM(CASE WHEN payment_method = 'QR' THEN amount ELSE 0 END), 0) AS qr_amount,
                       COUNT(*) AS receipt_count,
                       COALESCE(SUM(CASE WHEN payment_method = 'CASH' THEN 1 ELSE 0 END), 0) AS cash_count,
                       COALESCE(SUM(CASE WHEN payment_method = 'QR' THEN 1 ELSE 0 END), 0) AS qr_count
                FROM receipts
                WHERE receipt_type = 'INVOICE' AND paid_at >= ? AND paid_at < ?
                """, fromTs, toTs);
        Long exceptionCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM payment_events WHERE disposition IN ('MISMATCH','DUPLICATE','UNMATCHED','INVALID_SIGNATURE','REVIEW','EXPIRED')",
                Long.class);
        List<CashFlowReportResponse.DailyRow> daily = jdbc.query("""
                SELECT DATE(DATE_ADD(paid_at, INTERVAL 7 HOUR)) AS vn_date,
                       COALESCE(SUM(amount), 0) AS total_amount,
                       COALESCE(SUM(CASE WHEN payment_method = 'CASH' THEN amount ELSE 0 END), 0) AS cash_amount,
                       COALESCE(SUM(CASE WHEN payment_method = 'QR' THEN amount ELSE 0 END), 0) AS qr_amount,
                       COUNT(*) AS receipt_count
                FROM receipts
                WHERE receipt_type = 'INVOICE' AND paid_at >= ? AND paid_at < ?
                GROUP BY vn_date
                ORDER BY vn_date DESC
                """, (r, n) -> new CashFlowReportResponse.DailyRow(
                r.getObject("vn_date", LocalDate.class),
                ((BigDecimal) r.getBigDecimal("total_amount")).toPlainString(),
                ((BigDecimal) r.getBigDecimal("cash_amount")).toPlainString(),
                ((BigDecimal) r.getBigDecimal("qr_amount")).toPlainString(),
                r.getLong("receipt_count")), fromTs, toTs);
        return new CashFlowReportResponse(
                fromDate,
                toDate,
                asAmount(summary.get("total_collected")),
                asAmount(summary.get("cash_amount")),
                asAmount(summary.get("qr_amount")),
                asCount(summary.get("receipt_count")),
                asCount(summary.get("cash_count")),
                asCount(summary.get("qr_count")),
                exceptionCount == null ? 0L : exceptionCount,
                daily);
    }

    private static String asAmount(Object value) {
        return value == null ? "0" : ((BigDecimal) value).toPlainString();
    }

    private static long asCount(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }
}
