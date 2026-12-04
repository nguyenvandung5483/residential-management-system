package com.bluemoon.modules.fee.service;

import com.bluemoon.modules.fee.dto.StartFeePeriodResponse;
import com.bluemoon.modules.fee.entity.FeePeriod;
import com.bluemoon.modules.invoice.service.*;
import com.bluemoon.security.SessionUser;
import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
public class FeePeriodCollectionService {
    private final FeePeriodTimingService timing;
    private final InvoiceIssuanceService issuance;
    private final PaymentNotificationService notifications;
    private final JdbcTemplate jdbc;
    private final EntityManager em;

    public FeePeriodCollectionService(FeePeriodTimingService timing,InvoiceIssuanceService issuance,
            PaymentNotificationService notifications,JdbcTemplate jdbc,EntityManager em) {
        this.timing=timing;this.issuance=issuance;this.notifications=notifications;this.jdbc=jdbc;this.em=em;
    }

    /** The sole HTTP start workflow owns this transaction; all inner boundaries remain MANDATORY. */
    @Transactional
    public StartFeePeriodResponse start(SessionUser actor,Long periodId) {
        // Authorize, lock and refresh the same period row as configuration writes/close.
        // OPEN is checked even for a completed retry; a CLOSED period never starts again.
        timing.requireReady(actor,periodId);
        var previous=jdbc.query("SELECT * FROM fee_period_start_results WHERE fee_period_id=? FOR UPDATE",
                (r,n)->new StartFeePeriodResponse(periodId.toString(),r.getObject("collection_started_at",LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        r.getInt("invoice_count"),r.getLong("skipped_apartment_count"),r.getBigDecimal("total_amount")),periodId);
        if(!previous.isEmpty()) return previous.get(0);

        var invoices=issuance.issuePeriod(actor,periodId);
        var period=em.find(FeePeriod.class,periodId);
        BigDecimal total=BigDecimal.ZERO;
        for(var invoice:invoices) {
            notifications.record(invoice,period);
            total=total.add(invoice.getTotalAmount());
        }
        long apartments=em.createQuery("select count(a) from Apartment a",Long.class).getSingleResult();
        var result=new StartFeePeriodResponse(periodId.toString(),period.getCollectionStartedAt(),invoices.size(),apartments-invoices.size(),total);
        jdbc.update("INSERT INTO fee_period_start_results(fee_period_id,collection_started_at,invoice_count,skipped_apartment_count,total_amount) VALUES(?,?,?,?,?)",
                periodId,LocalDateTime.ofInstant(result.collectionStartedAt(),ZoneOffset.UTC),result.invoiceCount(),result.skippedApartmentCount(),result.totalAmount());
        return result;
    }
}
