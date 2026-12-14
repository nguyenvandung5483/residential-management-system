package com.bluemoon.modules.invoice.service;

import com.bluemoon.modules.fee.entity.FeePeriod;
import com.bluemoon.modules.invoice.entity.Invoice;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.*;
import java.time.*;

/** Append-only IN_APP records. The caller holds the period lock in its issuance transaction. */
@Service
public class PaymentNotificationService {
    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher events;
    public PaymentNotificationService(JdbcTemplate jdbc, ApplicationEventPublisher events) {
        this.jdbc=jdbc; this.events=events;
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void record(Invoice invoice, FeePeriod period) {
        var existing=jdbc.queryForList("SELECT id FROM payment_notifications WHERE invoice_id=? FOR UPDATE",Long.class,invoice.getId());
        if(!existing.isEmpty()) return;
        String message="Đợt thu "+period.getName()+"; hóa đơn "+invoice.getInvoiceNo()+"; số tiền "
                +invoice.getTotalAmount().toPlainString()+" VND; hạn thanh toán "+period.getDueDate()+".";
        jdbc.update("INSERT INTO payment_notifications(invoice_id,recipient_user_id,period_name,invoice_no,amount,due_date,message,created_at) VALUES(?,?,?,?,?,?,?,?)",
                invoice.getId(),invoice.getResponsibleUser().getId(),period.getName(),invoice.getInvoiceNo(),
                invoice.getTotalAmount(),period.getDueDate(),message,LocalDateTime.ofInstant(Instant.now(),ZoneOffset.UTC));
        events.publishEvent(new InvoicePaymentEmail(invoice.getResponsibleUser().getEmail(),
                invoice.getPayerNameSnapshot(), invoice.getApartmentCodeSnapshot(), period.getName(),
                invoice.getInvoiceNo(), invoice.getTotalAmount(), period.getDueDate()));
    }
}
