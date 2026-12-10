package com.bluemoon.modules.receipt.service;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.invoice.entity.InvoiceStatus;
import com.bluemoon.modules.invoice.repository.InvoiceItemRepository;
import com.bluemoon.modules.invoice.repository.InvoiceRepository;
import com.bluemoon.modules.receipt.dto.*;
import com.bluemoon.modules.receipt.entity.*;
import com.bluemoon.modules.fee.entity.FeePeriod;
import com.bluemoon.modules.receipt.repository.ReceiptRepository;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class PaymentCompletionService {
    private final InvoiceRepository invoices;
    private final InvoiceItemRepository items;
    private final ReceiptRepository receipts;
    private final AdminWriteGuard guard;
    private final EntityManager em;

    public PaymentCompletionService(InvoiceRepository invoices, InvoiceItemRepository items,
            ReceiptRepository receipts, AdminWriteGuard guard, EntityManager em) {
        this.invoices=invoices; this.items=items; this.receipts=receipts; this.guard=guard; this.em=em;
    }

    /** Outer cash/verified-bank workflow owns the transaction and any reconciliation event.
     * No HTTP endpoint is provided. In particular, null actor is allowed only for trusted QR adapters.
     */
    @Transactional(propagation=Propagation.MANDATORY)
    public PaymentCompletionResult complete(CompleteInvoicePaymentCommand c, SessionUser actor) {
        validate(c);
        if (c.paymentMethod()==PaymentMethod.CASH || actor!=null)
            guard.authorizeManagement(actor,"Only ADMIN/STAFF may confirm a cash payment");
        var period=lockPeriodForPayment(c.invoiceId());
        var invoice=invoices.findLockedForSettlement(c.invoiceId()).orElseThrow(()->error("INVOICE_NOT_FOUND", "Invoice not found"));
        // A locking current read must also replace a stale instance loaded by an outer transaction.
        em.refresh(invoice, LockModeType.PESSIMISTIC_WRITE);
        if (c.amount().compareTo(invoice.getTotalAmount())!=0)
            throw error("PAYMENT_AMOUNT_MISMATCH", "Payment must equal 100% of the invoice total");
        var existing=receipts.findLockedByInvoiceId(invoice.getId());
        if (existing.isPresent()) {
            var receipt=existing.get();
            if (invoice.getStatus()!=InvoiceStatus.PAID)
                throw error("PAYMENT_DATA_INCONSISTENT", "Receipt exists but invoice is not paid");
            boolean sameIdentity=c.paymentMethod()==receipt.getPaymentMethod()
                    && (c.paymentMethod()==PaymentMethod.CASH
                        ? c.requestId().equals(receipt.getRequestId())
                        : c.paymentChannel().equals(receipt.getPaymentChannel())
                          && c.sourceTransactionId().equals(receipt.getSourceTransactionId()));
            if (!sameIdentity) throw error("INVOICE_ALREADY_PAID", "A different payment already settled this invoice; reconcile the second real transfer separately");
            if (!Objects.equals(c.payerName(),receipt.getPayerNameSnapshot())
                    || !c.paidAt().truncatedTo(ChronoUnit.MICROS).equals(receipt.getPaidAt())
                    || !Objects.equals(c.note(),receipt.getNote())
                    || !c.paymentChannel().equals(receipt.getPaymentChannel())
                    || !Objects.equals(actor==null?null:actor.id(), receipt.getConfirmedBy()==null?null:receipt.getConfirmedBy().getId()))
                throw error("PAYMENT_RETRY_CONFLICT", "Payment identity was reused with different confirmation data");
            // A provider transaction can be retried with another request key, but never steal one.
            if (!c.requestId().equals(receipt.getRequestId()) && receipts.existsByRequestId(c.requestId()))
                throw error("PAYMENT_IDENTITY_CONFLICT", "Request key belongs to another collection");
            return result(receipt,true);
        }
        if (period.isCollectionPaused())
            throw error("FEE_PERIOD_PAUSED", "Đợt thu đang tạm dừng. Vui lòng tiếp tục đợt thu trước khi nhận thanh toán.");
        if (invoice.getStatus()!=InvoiceStatus.UNPAID)
            throw error("PAYMENT_DATA_INCONSISTENT", "Paid invoice has no receipt; manual reconciliation is required");
        if (receipts.existsByRequestId(c.requestId()) || (c.sourceTransactionId()!=null
                && receipts.existsByPaymentChannelAndSourceTransactionId(c.paymentChannel(),c.sourceTransactionId())))
            throw error("PAYMENT_IDENTITY_CONFLICT", "Request or real transaction already belongs to another collection");
        var lines=items.findByInvoiceIdOrderByIdAsc(invoice.getId());
        if (lines.isEmpty() || lines.stream().map(i->i.getAmount()).reduce(BigDecimal.ZERO,BigDecimal::add).compareTo(invoice.getTotalAmount())!=0)
            throw error("INVOICE_ITEMS_INVALID", "Invoice items must be non-empty and sum to the invoice total");
        // Preserve fractional unit prices and quantities without losing snapshot precision.
        var snapshots=lines.stream().map(i->new ReceiptItemSnapshot(i.getFeeNameSnapshot(),i.getUnitSnapshot(),
                i.getQuantitySnapshot().toPlainString(),i.getUnitPriceSnapshot(),i.getAmount().longValueExact())).toList();
        var receipt=new Receipt("PT"+UUID.randomUUID().toString().replace("-","").substring(0,30),
                ReceiptType.INVOICE,c.paymentMethod(),invoice.getId(),null,invoice.getHousehold(),invoice.getApartment(),
                invoice.getResponsibleUser(),c.payerName(),invoice.getApartmentCodeSnapshot(),invoice.getFeePeriod().getName(),
                snapshots,c.amount().longValueExact(),actor==null?null:em.getReference(UserAccount.class,actor.id()),
                c.paymentChannel(),c.paidAt(),c.note(),c.requestId(),c.sourceTransactionId());
        receipts.saveAndFlush(receipt);
        invoice.markPaid();
        em.flush();
        return result(receipt,false);
    }

    /** Lock order: actor -> period -> invoice -> receipt, shared with issuance and pause. */
    @Transactional(propagation=Propagation.MANDATORY)
    public FeePeriod lockPeriodForPayment(Long invoiceId) {
        var ids=em.createQuery("select i.feePeriod.id from Invoice i where i.id=:id", Long.class)
                .setParameter("id",invoiceId).getResultList();
        if(ids.isEmpty()) throw new BusinessException(HttpStatus.NOT_FOUND,"INVOICE_NOT_FOUND","Không tìm thấy hóa đơn",Map.of());
        var period=em.find(FeePeriod.class,ids.get(0),LockModeType.PESSIMISTIC_WRITE);
        em.refresh(period,LockModeType.PESSIMISTIC_WRITE);
        return period;
    }
    private PaymentCompletionResult result(Receipt r, boolean replay) {
        return new PaymentCompletionResult(r.getId(),r.getReceiptCode(),r.getInvoiceId(),BigDecimal.valueOf(r.getAmount()),r.getPaidAt(),replay);
    }
    private void validate(CompleteInvoicePaymentCommand c) {
        if(c==null || c.invoiceId()==null || c.invoiceId()<=0 || c.amount()==null || c.paymentMethod()==null || c.paidAt()==null)
            throw error("PAYMENT_INVALID", "Invoice, exact amount, method and actual collection time are required");
        try { if(c.amount().signum()<=0 || c.amount().setScale(0,RoundingMode.UNNECESSARY).precision()>18) throw new ArithmeticException(); }
        catch(ArithmeticException e){throw error("PAYMENT_INVALID", "Amount must be a positive whole VND value of at most 18 digits");}
        if(!identity(c.requestId(),100) || !identity(c.paymentChannel(),64)
                || c.payerName()==null || c.payerName().isBlank() || c.payerName().length()>120
                || (c.note()!=null && c.note().length()>500)
                || (c.paymentMethod()==PaymentMethod.CASH && c.sourceTransactionId()!=null)
                || (c.paymentMethod()==PaymentMethod.QR && !identity(c.sourceTransactionId(),100)))
            throw error("PAYMENT_INVALID", "Invalid payment identity, payer snapshot or confirmation metadata");
    }
    private boolean identity(String value,int max){return value!=null && value.length()<=max && value.matches("[A-Za-z0-9_.:/-]+");}
    private BusinessException error(String code,String message){return new BusinessException(HttpStatus.CONFLICT,code,message,Map.of());}
}
