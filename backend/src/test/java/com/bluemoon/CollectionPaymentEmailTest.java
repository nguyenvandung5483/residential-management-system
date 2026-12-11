package com.bluemoon;

import com.bluemoon.modules.billing.entity.*;
import com.bluemoon.modules.billing.repository.NotificationLogRepository;
import com.bluemoon.modules.billing.service.*;
import com.bluemoon.modules.invoice.service.*;
import com.bluemoon.modules.fee.entity.FeePeriod;
import com.bluemoon.modules.user.entity.UserAccount;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Properties;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CollectionPaymentEmailTest {
    @Test void donationEmailEscapesContentAndLogsDelivery() throws Exception {
        var sender = mock(JavaMailSender.class);
        var logs = mock(NotificationLogRepository.class);
        var service = mailService(sender, logs);
        var message = new MimeMessage(Session.getInstance(new Properties()));
        when(sender.createMimeMessage()).thenReturn(message);
        service.sendDonationCampaignEmail(new com.bluemoon.modules.donation.service.DonationCampaignEmail(
                "resident@example.com", "<Resident>", "DGTEST", "Campaign", "<Purpose>",
                LocalDate.of(2026,12,7), LocalDate.of(2026,12,31)));
        verify(sender).send(message);
        var multipart = (jakarta.mail.Multipart) message.getContent();
        var nested = (jakarta.mail.Multipart) multipart.getBodyPart(0).getContent();
        assertThat(nested.getBodyPart(0).getContent().toString())
                .contains("&lt;Resident&gt;", "&lt;Purpose&gt;", "07/12/2026", "31/12/2026", "/donation-campaigns", "không tạo công nợ");
        var entry = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logs).save(entry.capture());
        assertThat(entry.getValue().getNotificationType()).isEqualTo(NotificationType.DONATION_CAMPAIGN);
        assertThat(entry.getValue().getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test void sendsOnlyAfterCommitAndNeverAfterRollback() {
        var sender = mock(JavaMailSender.class);
        var logs = mock(NotificationLogRepository.class);
        var service = mailService(sender, logs);
        when(sender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));
        try (var context = new org.springframework.context.annotation.AnnotationConfigApplicationContext()) {
            context.registerBean(org.springframework.transaction.event.TransactionalEventListenerFactory.class);
            context.registerBean(EmailNotificationService.class, () -> service);
            context.refresh();
            ReflectionTestUtils.setField(service, "mailEnabled", true);
            ReflectionTestUtils.setField(service, "fromEmail", "admin@example.com");
            // No transaction: the listener must not send.
            context.publishEvent(email("household@example.com"));
            verifyNoInteractions(sender);
            for (int completion : new int[]{
                    org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK,
                    org.springframework.transaction.support.TransactionSynchronization.STATUS_COMMITTED}) {
                org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
                org.springframework.transaction.support.TransactionSynchronizationManager.setActualTransactionActive(true);
                try {
                    context.publishEvent(email("household@example.com"));
                    verifyNoInteractions(sender);
                    for (var synchronization : org.springframework.transaction.support.TransactionSynchronizationManager.getSynchronizations()) {
                        synchronization.afterCompletion(completion);
                    }
                } finally {
                    org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
                    org.springframework.transaction.support.TransactionSynchronizationManager.setActualTransactionActive(false);
                }
            }
            verify(sender, times(1)).send(any(MimeMessage.class));
        }
    }

    @Test void publishesSnapshotOnlyForNewNotification() {
        var jdbc = mock(JdbcTemplate.class);
        var events = mock(ApplicationEventPublisher.class);
        var service = new PaymentNotificationService(jdbc, events);
        var invoice = mock(com.bluemoon.modules.invoice.entity.Invoice.class);
        var user = mock(UserAccount.class);
        var period = mock(FeePeriod.class);
        when(invoice.getId()).thenReturn(12L);
        when(invoice.getResponsibleUser()).thenReturn(user);
        when(user.getEmail()).thenReturn("household@example.com");
        when(invoice.getPayerNameSnapshot()).thenReturn("Chủ hộ");
        when(invoice.getApartmentCodeSnapshot()).thenReturn("A101");
        when(invoice.getInvoiceNo()).thenReturn("INV-12");
        when(invoice.getTotalAmount()).thenReturn(new BigDecimal("496000"));
        when(period.getName()).thenReturn("Tháng 12");
        when(period.getDueDate()).thenReturn(LocalDate.of(2026, 12, 31));
        when(jdbc.queryForList(anyString(), eq(Long.class), eq(12L)))
                .thenReturn(List.of())
                .thenReturn(List.of(1L));
        service.record(invoice, period);
        service.record(invoice, period);
        var event = ArgumentCaptor.forClass(Object.class);
        verify(events, times(1)).publishEvent(event.capture());
        assertThat(event.getValue()).isEqualTo(new InvoicePaymentEmail("household@example.com",
                "Chủ hộ", "A101", "Tháng 12", "INV-12", new BigDecimal("496000"), LocalDate.of(2026,12,31)));
    }

    @Test void sendsPaymentDetailsAndLogsDelivery() throws Exception {
        var sender = mock(JavaMailSender.class);
        var logs = mock(NotificationLogRepository.class);
        var service = mailService(sender, logs);
        var message = new MimeMessage(Session.getInstance(new Properties()));
        when(sender.createMimeMessage()).thenReturn(message);
        service.sendCollectionStartedEmail(email("household@example.com"));
        verify(sender).send(message);
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("household@example.com");
        assertThat(message.getSubject()).contains("INV-12", "Tháng 12", "A101");
        // HTML parts remain UTF-8 text before MIME transfer encoding.
        var multipart = (jakarta.mail.Multipart) message.getContent();
        var nested = (jakarta.mail.Multipart) multipart.getBodyPart(0).getContent();
        assertThat(nested.getBodyPart(0).getContent().toString())
                .contains("496.000", "31/12/2026", "INV-12", "&lt;Chủ hộ&gt;", "/login");
        var log = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logs).save(log.capture());
        assertThat(log.getValue().getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test void missingEmailIsSkippedAndSmtpFailureIsLogged() {
        var sender = mock(JavaMailSender.class);
        var logs = mock(NotificationLogRepository.class);
        var service = mailService(sender, logs);
        service.sendCollectionStartedEmail(email(null));
        verifyNoInteractions(sender);
        when(sender.createMimeMessage()).thenThrow(new IllegalStateException("SMTP unavailable"));
        assertThatCode(() -> service.sendCollectionStartedEmail(email("household@example.com"))).doesNotThrowAnyException();
        var log = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logs, times(2)).save(log.capture());
        assertThat(log.getAllValues()).extracting(NotificationLog::getStatus)
                .containsExactly(NotificationStatus.SKIPPED, NotificationStatus.FAILED);
    }

    private EmailNotificationService mailService(JavaMailSender sender, NotificationLogRepository logs) {
        var service = new EmailNotificationService(sender, logs);
        ReflectionTestUtils.setField(service, "mailEnabled", true);
        ReflectionTestUtils.setField(service, "fromEmail", "admin@example.com");
        ReflectionTestUtils.setField(service, "fromName", "BlueMoon");
        ReflectionTestUtils.setField(service, "frontendUrl", "http://localhost:5173");
        return service;
    }
    private InvoicePaymentEmail email(String recipient) {
        return new InvoicePaymentEmail(recipient, "<Chủ hộ>", "A101", "Tháng 12", "INV-12",
                new BigDecimal("496000"), LocalDate.of(2026,12,31));
    }
}
