package com.bluemoon.modules.receipt.service;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.invoice.entity.InvoiceStatus;
import com.bluemoon.modules.invoice.repository.InvoiceRepository;
import com.bluemoon.modules.invoice.service.InvoiceQueryService;
import com.bluemoon.modules.receipt.dto.*;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QrPaymentService {
    private static final String CHANNEL = "MOCK_QR";

    private final JdbcTemplate db;
    private final InvoiceRepository invoices;
    private final InvoiceQueryService queries;
    private final PaymentCompletionService completion;
    private final QrSettlementService settlement;
    private final PaymentEventAuditService audit;
    private final UserRepository users;
    private final EntityManager em;
    private final String mode;
    private final String secret;
    private final boolean devProfile;

    public QrPaymentService(JdbcTemplate db, InvoiceRepository invoices, InvoiceQueryService queries,
            PaymentCompletionService completion, QrSettlementService settlement, PaymentEventAuditService audit,
            UserRepository users, EntityManager em, Environment environment,
            @Value("${app.payment.qr.mode:mock}") String mode,
            @Value("${app.payment.qr.callback-secret:bluemoon-mock-only}") String secret) {
        this.db = db;
        this.invoices = invoices;
        this.queries = queries;
        this.completion = completion;
        this.settlement = settlement;
        this.audit = audit;
        this.users = users;
        this.em = em;
        this.mode = mode;
        this.secret = secret;
        this.devProfile = environment.acceptsProfiles(Profiles.of("dev"));
    }

    private boolean mockEnabled() {
        return devProfile && "mock".equalsIgnoreCase(mode);
    }

    @Transactional
    public QrPaymentResponse open(SessionUser actor, long invoiceId, CreateQrPaymentRequest request) {
        requireMock();
        var view = queries.detail(actor, invoiceId);
        var old = db.query("SELECT id,invoice_id,provider_reference,expected_amount,currency,status,expires_at "
                        + "FROM payment_transactions WHERE payment_channel=? AND request_id=?",
                (rs, n) -> new QrPaymentResponse(Long.toString(rs.getLong("id")),
                        Long.toString(rs.getLong("invoice_id")), rs.getString("provider_reference"),
                        rs.getBigDecimal("expected_amount").toPlainString(), rs.getString("currency"),
                        rs.getString("status"), mockPayload(rs.getString("provider_reference")),
                        rs.getTimestamp("expires_at").toInstant()), CHANNEL, request.requestId());
        if (!old.isEmpty()) {
            var existing = old.get(0);
            if (!existing.invoiceId().equals(Long.toString(invoiceId))) {
                throw fail(HttpStatus.CONFLICT, "PAYMENT_IDENTITY_CONFLICT", "requestId already belongs to another invoice");
            }
            return existing;
        }
        if (view.status() != InvoiceStatus.UNPAID) {
            throw fail(HttpStatus.CONFLICT, "INVOICE_ALREADY_PAID", "Invoice is no longer unpaid");
        }

        var period = completion.lockPeriodForPayment(invoiceId);
        if (period.isCollectionPaused()) {
            throw fail(HttpStatus.CONFLICT, "FEE_PERIOD_PAUSED", "Collection for this period is paused");
        }
        var invoice = invoices.findLockedForSettlement(invoiceId)
                .orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "INVOICE_NOT_FOUND", "Invoice not found"));
        em.refresh(invoice, LockModeType.PESSIMISTIC_WRITE);
        if (invoice.getStatus() != InvoiceStatus.UNPAID) {
            throw fail(HttpStatus.CONFLICT, "INVOICE_ALREADY_PAID", "Invoice is no longer unpaid");
        }

        String reference = "MOCK-" + UUID.randomUUID();
        Instant expiry = Instant.now().plus(Duration.ofMinutes(15));
        var key = new GeneratedKeyHolder();
        db.update(connection -> {
            var statement = connection.prepareStatement(
                    "INSERT INTO payment_transactions(invoice_id,payment_channel,request_id,provider_reference,"
                            + "expected_amount,currency,status,expires_at) VALUES(?,?,?,?,?,'VND','PENDING',?)",
                    new String[] {"id"});
            statement.setLong(1, invoiceId);
            statement.setString(2, CHANNEL);
            statement.setString(3, request.requestId());
            statement.setString(4, reference);
            statement.setBigDecimal(5, invoice.getTotalAmount());
            statement.setTimestamp(6, java.sql.Timestamp.from(expiry));
            return statement;
        }, key);
        long transactionId = Objects.requireNonNull(key.getKey()).longValue();
        return new QrPaymentResponse(Long.toString(transactionId), Long.toString(invoiceId), reference,
                invoice.getTotalAmount().toPlainString(), "VND", "PENDING", mockPayload(reference), expiry);
    }

    public Map<String, Object> callback(QrCallbackRequest payload, String signature) {
        requireMock();
        boolean valid = PaymentSignature.verify(payload, secret, signature);
        if (db.queryForObject("SELECT COUNT(*) FROM payment_events WHERE payment_channel=? AND event_id=?",
                Integer.class, CHANNEL, payload.eventId()) > 0) {
            return Map.of("accepted", true, "duplicate", true);
        }
        Long transactionId = findTransaction(payload.providerReference());
        if (transactionId == null) {
            audit.record(null, CHANNEL, payload, valid, "UNMATCHED");
            return Map.of("accepted", false, "disposition", "UNMATCHED");
        }
        if (!valid) {
            audit.record(transactionId, CHANNEL, payload, false, "INVALID_SIGNATURE");
            return Map.of("accepted", false, "disposition", "INVALID_SIGNATURE");
        }

        var transaction = db.queryForMap(
                "SELECT expected_amount,currency,expires_at FROM payment_transactions WHERE id=?", transactionId);
        BigDecimal expectedAmount = (BigDecimal) transaction.get("expected_amount");
        if (!"VND".equals(payload.currency()) || payload.amount().compareTo(expectedAmount) != 0) {
            mark(transactionId, payload, "MISMATCH", true);
            return Map.of("accepted", true, "disposition", "MISMATCH");
        }
        if ("PENDING".equals(payload.status())) {
            audit.record(transactionId, CHANNEL, payload, true, "PENDING");
            return Map.of("accepted", true, "disposition", "PENDING");
        }
        if ("FAILED".equals(payload.status())) {
            mark(transactionId, payload, "FAILED", true);
            return Map.of("accepted", true, "disposition", "FAILED");
        }
        Instant expiry = asInstant(transaction.get("expires_at"));
        if ("EXPIRED".equals(payload.status()) || expiry.isBefore(Instant.now())) {
            mark(transactionId, payload, "EXPIRED", true);
            return Map.of("accepted", true, "disposition", "EXPIRED");
        }

        try {
            settlement.settle(transactionId, payload);
            audit.record(transactionId, CHANNEL, payload, true, "SETTLED");
            return Map.of("accepted", true, "disposition", "SETTLED");
        } catch (BusinessException exception) {
            String disposition = "INVOICE_ALREADY_PAID".equals(exception.code()) ? "DUPLICATE" : "REVIEW";
            mark(transactionId, payload, disposition, true);
            return Map.of("accepted", true, "disposition", disposition);
        } catch (RuntimeException exception) {
            mark(transactionId, payload, "REVIEW", true);
            return Map.of("accepted", true, "disposition", "REVIEW");
        }
    }

    @Transactional
    public QrPaymentResponse simulate(SessionUser actor, long transactionId) {
        var row = db.queryForMap("SELECT invoice_id,provider_reference,expected_amount FROM payment_transactions WHERE id=?",
                transactionId);
        queries.detail(actor, ((Number) row.get("invoice_id")).longValue());
        requireMock();
        var payload = new QrCallbackRequest("SIM-" + UUID.randomUUID(), (String) row.get("provider_reference"),
                "BANK-MOCK-" + UUID.randomUUID(), (BigDecimal) row.get("expected_amount"), "VND", "SUCCESS");
        callback(payload, PaymentSignature.sign(payload, secret));
        return status(actor, transactionId);
    }

    @Transactional
    public QrPaymentResponse status(SessionUser actor, long transactionId) {
        var row = db.queryForMap("SELECT id,invoice_id,provider_reference,expected_amount,currency,status,expires_at "
                + "FROM payment_transactions WHERE id=?", transactionId);
        queries.detail(actor, ((Number) row.get("invoice_id")).longValue());
        Instant expiry = asInstant(row.get("expires_at"));
        String state = (String) row.get("status");
        if ("PENDING".equals(state) && expiry.isBefore(Instant.now())) {
            db.update("UPDATE payment_transactions SET status='EXPIRED' WHERE id=? AND status='PENDING'", transactionId);
            state = "EXPIRED";
        }
        return new QrPaymentResponse(row.get("id").toString(), row.get("invoice_id").toString(),
                (String) row.get("provider_reference"), ((BigDecimal) row.get("expected_amount")).toPlainString(),
                (String) row.get("currency"), state, mockPayload((String) row.get("provider_reference")), expiry);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReconciliationItem> exceptions(SessionUser actor, int page, int size) {
        authorizeManager(actor);
        if (page < 0 || size < 1 || size > 100) {
            throw fail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid page or page size");
        }
        int offset = page * size;
        List<ReconciliationItem> rows = db.query("SELECT e.id,e.payment_transaction_id,t.invoice_id,e.payment_channel,"
                        + "e.provider_reference,e.source_transaction_id,e.event_id,t.expected_amount,e.amount,e.currency,"
                        + "e.provider_status,e.disposition,e.signature_valid,e.received_at FROM payment_events e "
                        + "LEFT JOIN payment_transactions t ON t.id=e.payment_transaction_id "
                        + "WHERE e.disposition IN ('MISMATCH','DUPLICATE','UNMATCHED','INVALID_SIGNATURE','REVIEW','EXPIRED') "
                        + "ORDER BY e.received_at DESC,e.id DESC LIMIT ? OFFSET ?",
                (rs, n) -> new ReconciliationItem(Long.toString(rs.getLong(1)),
                        rs.getObject(2) == null ? null : rs.getString(2),
                        rs.getObject(3) == null ? null : rs.getString(3), rs.getString(4), rs.getString(5),
                        rs.getString(6), rs.getString(7), rs.getBigDecimal(8), rs.getBigDecimal(9),
                        rs.getString(10), rs.getString(11), rs.getString(12), rs.getBoolean(13),
                        rs.getTimestamp(14).toInstant()), size, offset);
        long total = db.queryForObject("SELECT COUNT(*) FROM payment_events WHERE disposition IN "
                + "('MISMATCH','DUPLICATE','UNMATCHED','INVALID_SIGNATURE','REVIEW','EXPIRED')", Long.class);
        return new PageResponse<>(rows, page, size, total, (int) Math.ceil((double) total / size));
    }

    private Long findTransaction(String reference) {
        List<Long> ids = db.query("SELECT id FROM payment_transactions WHERE payment_channel=? AND provider_reference=?",
                (rs, n) -> rs.getLong(1), CHANNEL, reference);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private void mark(long id, QrCallbackRequest payload, String disposition, boolean valid) {
        String transactionStatus = "DUPLICATE".equals(disposition) ? "DUPLICATE" : disposition;
        db.update("UPDATE payment_transactions SET received_amount=?,status=? WHERE id=?",
                payload.amount(), transactionStatus, id);
        audit.record(id, CHANNEL, payload, valid, disposition);
    }

    private void authorizeManager(SessionUser actor) {
        if (actor == null || users.findById(actor.id()).filter(user -> user.isActive()
                && user.getAuthVersion() == actor.authVersion()
                && (user.getRole() == Role.ADMIN || user.getRole() == Role.STAFF)).isEmpty()) {
            throw fail(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only ADMIN/STAFF may reconcile payments");
        }
    }

    private void requireMock() {
        if (!mockEnabled()) {
            throw fail(HttpStatus.SERVICE_UNAVAILABLE, "QR_PROVIDER_NOT_CONFIGURED",
                    "A real QR payment provider is not configured; mock payments are available in dev only");
        }
    }

    private static Instant asInstant(Object value) {
        if (value instanceof java.sql.Timestamp ts) {
            return ts.toInstant();
        }
        if (value instanceof java.time.LocalDateTime ldt) {
            return ldt.toInstant(java.time.ZoneOffset.UTC);
        }
        throw new IllegalStateException("Unsupported timestamp value: " + value);
    }

    private static String mockPayload(String reference) {
        return "BLUEMOON-MOCK://PAY/" + reference;
    }

    private static BusinessException fail(HttpStatus status, String code, String message) {
        return new BusinessException(status, code, message, Map.of());
    }
}
