package com.bluemoon.modules.invoice.statistics;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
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
}
