package com.bluemoon.modules.receipt.service;

import com.bluemoon.modules.invoice.repository.InvoiceRepository;
import com.bluemoon.modules.receipt.dto.CompleteInvoicePaymentCommand;
import com.bluemoon.modules.receipt.dto.PaymentCompletionResult;
import com.bluemoon.modules.receipt.dto.QrCallbackRequest;
import com.bluemoon.modules.receipt.entity.PaymentMethod;
import com.bluemoon.modules.receipt.repository.ReceiptRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QrSettlementService {
    private final InvoiceRepository invoices;
    private final PaymentCompletionService completion;
    private final JdbcTemplate db;
    private final EntityManager em;
    private final ReceiptRepository receipts;

    public QrSettlementService(InvoiceRepository invoices, PaymentCompletionService completion,
            JdbcTemplate db, EntityManager em, ReceiptRepository receipts) {
        this.invoices = invoices;
        this.completion = completion;
        this.db = db;
        this.em = em;
        this.receipts = receipts;
    }

    @Transactional
    public PaymentCompletionResult settle(long transactionId, QrCallbackRequest callback) {
        // Keep the common lock order: period -> transaction -> invoice -> receipt.
        Long invoiceId = db.queryForObject("SELECT invoice_id FROM payment_transactions WHERE id=?", Long.class, transactionId);
        completion.lockPeriodForPayment(invoiceId);
        var transaction = db.queryForMap("SELECT payment_channel FROM payment_transactions WHERE id=? FOR UPDATE", transactionId);
        var invoice = invoices.findLockedForSettlement(invoiceId).orElseThrow();
        em.refresh(invoice, LockModeType.PESSIMISTIC_WRITE);
        Instant paidAt = receipts.findLockedByInvoiceId(invoiceId)
                .filter(existing -> callback.sourceTransactionId().equals(existing.getSourceTransactionId()))
                .map(receipt -> receipt.getPaidAt()).orElseGet(Instant::now);
        var command = new CompleteInvoicePaymentCommand(invoiceId, callback.amount(), PaymentMethod.QR,
                "qr:" + callback.eventId(), (String) transaction.get("payment_channel"),
                callback.sourceTransactionId(), invoice.getPayerNameSnapshot(), paidAt, null);
        var result = completion.complete(command, null);
        db.update("UPDATE payment_transactions SET received_amount=?,status='SUCCESS' WHERE id=?",
                callback.amount(), transactionId);
        return result;
    }
}
