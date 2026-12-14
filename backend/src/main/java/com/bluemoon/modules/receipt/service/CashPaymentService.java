package com.bluemoon.modules.receipt.service;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.invoice.repository.InvoiceRepository;
import com.bluemoon.modules.receipt.dto.*;
import com.bluemoon.modules.receipt.entity.PaymentMethod;
import com.bluemoon.modules.receipt.repository.ReceiptRepository;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Map;

@Service
public class CashPaymentService {
    private final AdminWriteGuard guard;
    private final InvoiceRepository invoices;
    private final ReceiptRepository receipts;
    private final PaymentCompletionService completion;
    private final EntityManager em;
    public CashPaymentService(AdminWriteGuard guard,InvoiceRepository invoices,ReceiptRepository receipts,
            PaymentCompletionService completion,EntityManager em) {
        this.guard=guard;this.invoices=invoices;this.receipts=receipts;this.completion=completion;this.em=em;
    }
    @Transactional
    public CashPaymentResponse collect(SessionUser actor,Long invoiceId,CashPaymentRequest request) {
        guard.authorizeManagement(actor,"Chỉ ADMIN/STAFF được xác nhận thu tiền mặt");
        if(request==null || !Boolean.TRUE.equals(request.confirmed()) || request.requestId()==null
                || !request.requestId().matches("[A-Za-z0-9_.:/-]{1,100}"))
            throw new BusinessException(HttpStatus.BAD_REQUEST,"CASH_CONFIRMATION_REQUIRED",
                    "Cần xác nhận đã nhận đủ tiền và cung cấp mã yêu cầu hợp lệ",Map.of());
        completion.lockPeriodForPayment(invoiceId);
        var invoice=invoices.findLockedForSettlement(invoiceId).orElseThrow(()->new BusinessException(
                HttpStatus.NOT_FOUND,"INVOICE_NOT_FOUND","Không tìm thấy hóa đơn",Map.of()));
        em.refresh(invoice,LockModeType.PESSIMISTIC_WRITE);
        var existing=receipts.findLockedByInvoiceId(invoiceId);
        // Only the original operation may reuse its server-assigned collection timestamp.
        var paidAt=existing.filter(r->r.getPaymentMethod()==PaymentMethod.CASH
                && request.requestId().equals(r.getRequestId())).map(r->r.getPaidAt()).orElseGet(Instant::now);
        return CashPaymentResponse.from(completion.complete(new CompleteInvoicePaymentCommand(invoice.getId(),
                invoice.getTotalAmount(),PaymentMethod.CASH,request.requestId(),"CASH_COUNTER",null,
                invoice.getPayerNameSnapshot(),paidAt,null),actor));
    }
}
