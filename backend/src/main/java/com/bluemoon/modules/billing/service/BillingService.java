package com.bluemoon.modules.billing.service;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.billing.dto.*;
import com.bluemoon.modules.billing.entity.InvoiceStatus;
import com.bluemoon.modules.billing.repository.NotificationLogRepository;
import com.bluemoon.modules.fee.service.FeePeriodCollectionService;
import com.bluemoon.modules.invoice.service.InvoiceQueryService;
import com.bluemoon.modules.invoice.service.InvoicePaymentEmail;
import com.bluemoon.modules.receipt.service.PaymentCompletionService;
import com.bluemoon.modules.receipt.dto.CompleteInvoicePaymentCommand;
import com.bluemoon.modules.receipt.entity.PaymentMethod;
import com.bluemoon.security.SessionUser;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;

/** SePay uses the same invoices and receipts as the fee-period start workflow. */
@Service
@Transactional
public class BillingService {
    private final InvoiceQueryService queries;
    private final FeePeriodCollectionService collection;
    private final PaymentCompletionService payments;
    private final NotificationLogRepository logs;
    private final EmailNotificationService emails;
    private final VietQrService qr;
    private final EntityManager em;
    @Value("$"+"{bluemoon.payment.webhook-secret:}") private String webhookSecret;
    @org.springframework.beans.factory.annotation.Autowired
    private com.bluemoon.config.IntegrationSettings settings;
    public BillingService(InvoiceQueryService queries, FeePeriodCollectionService collection,
            PaymentCompletionService payments, NotificationLogRepository logs, EmailNotificationService emails,
            VietQrService qr, EntityManager em) {
        this.queries=queries; this.collection=collection; this.payments=payments;
        this.logs=logs; this.emails=emails; this.qr=qr; this.em=em;
    }
    public IssueInvoicesResponse issueInvoicesForPeriod(Long periodId,SessionUser actor) {
        var r=collection.start(actor,periodId);
        return new IssueInvoicesResponse(periodId,r.invoiceCount(),Math.toIntExact(r.skippedApartmentCount()),r.invoiceCount());
    }
    @Transactional(readOnly=true)
    public PageResponse<InvoiceResponse> listInvoices(Long periodId,InvoiceStatus status,String q,int page,int size,SessionUser actor) {
        var r=queries.list(actor,q,periodId,null,null,status==InvoiceStatus.OVERDUE?"UNPAID":status==null?"":status.name(),
                status==InvoiceStatus.OVERDUE?true:null,page,size,"issuedAt,desc");
        return new PageResponse<>(r.items().stream().map(this::response).toList(),r.page(),r.size(),r.totalElements(),r.totalPages());
    }
    @Transactional(readOnly=true)
    public List<InvoiceResponse> listMyInvoices(SessionUser actor) {
        var result=new ArrayList<InvoiceResponse>();
        for(int page=0;;page++) {
            var batch=queries.list(actor,"",null,null,null,"",null,page,100,"issuedAt,desc");
            batch.items().stream().map(this::response).forEach(result::add);
            if(page+1>=batch.totalPages())return result;
        }
    }
    @Transactional(readOnly=true)
    public InvoiceResponse getInvoice(Long id,SessionUser actor) { return response(queries.detail(actor,id)); }
    @Transactional(readOnly=true)
    public PaymentQrResponse getPaymentQr(Long id,SessionUser actor) { return qr.buildQrResponse(getInvoice(id,actor)); }
    public InvoiceResponse confirmPaymentManual(Long id,ConfirmPaymentRequest request,SessionUser actor) {
        if(request==null || request.method()!=com.bluemoon.modules.billing.entity.PaymentMethod.CASH)
            throw error("BANK_CONFIRMATION_REQUIRED","Chuyển khoản phải được xác nhận qua SePay");
        var visible=queries.detail(actor,id);
        payments.complete(new CompleteInvoicePaymentCommand(id,new BigDecimal(visible.totalAmount()),PaymentMethod.CASH,
                request.transactionRef()==null?"cash-"+UUID.randomUUID():request.transactionRef(),"CASH",null,
                visible.payerNameSnapshot(),Instant.now(),null),actor);
        return getInvoice(id,actor);
    }
    public InvoiceResponse handleBankWebhook(String secret,PaymentWebhookRequest request) {
        String webhookSecret = settings == null ? this.webhookSecret : settings.value("webhookSecret");
        if(webhookSecret==null || webhookSecret.isBlank() || !webhookSecret.equals(secret))
            throw new BusinessException(HttpStatus.UNAUTHORIZED,"INVALID_WEBHOOK_SECRET","Webhook secret không hợp lệ",Map.of());
        if(request==null)throw error("INVALID_WEBHOOK_PAYLOAD","Thiếu giao dịch");
        return processIncomingTransfer(request.transactionRef(),request.content(),request.transferAmount());
    }
    public InvoiceResponse processIncomingTransfer(String reference,String content,BigDecimal amount) {
        if(reference==null || !reference.matches("[A-Za-z0-9_.:/-]{1,90}") || content==null || amount==null)
            throw error("INVALID_WEBHOOK_PAYLOAD","Thiếu mã giao dịch, nội dung hoặc số tiền");
        var matcher=Pattern.compile("(?i)BM(\\d+)H(\\d+)").matcher(content);
        if(!matcher.find())throw error("PAYMENT_CODE_NOT_FOUND","Không tìm thấy mã thanh toán");
        var matches=em.createQuery("select i from Invoice i where i.feePeriod.id=:period and i.household.id=:household",com.bluemoon.modules.invoice.entity.Invoice.class)
                .setParameter("period",Long.valueOf(matcher.group(1))).setParameter("household",Long.valueOf(matcher.group(2))).getResultList();
        if(matches.size()!=1)throw error("INVOICE_NOT_FOUND","Không tìm thấy hóa đơn");
        var invoice=matches.get(0);
        var prior=em.createQuery("select r from Receipt r where r.paymentChannel='SEPAY' and r.sourceTransactionId=:reference",com.bluemoon.modules.receipt.entity.Receipt.class)
                .setParameter("reference",reference).getResultList();
        if(!prior.isEmpty()) {
            var r=prior.get(0);
            if(!Objects.equals(r.getInvoiceId(),invoice.getId()) || BigDecimal.valueOf(r.getAmount()).compareTo(amount)!=0)
                throw error("PAYMENT_IDENTITY_CONFLICT","Giao dịch đã thuộc khoản thanh toán khác");
            return responseForId(invoice.getId());
        }
        payments.complete(new CompleteInvoicePaymentCommand(invoice.getId(),amount,PaymentMethod.QR,"sepay-"+reference,
                "SEPAY",reference,invoice.getPayerNameSnapshot(),Instant.now(),null),null);
        return responseForId(invoice.getId());
    }
    public void sendReminder(Long id,SessionUser actor) {
        var i=getInvoice(id,actor);
        if(i.status()==InvoiceStatus.PAID)throw error("ALREADY_PAID","Hóa đơn đã thanh toán");
        emails.sendPaymentRequestEmail(new InvoicePaymentEmail(i.recipientEmail(),i.recipientName(),i.apartmentCode(),i.feePeriodName(),i.paymentCode(),i.totalAmount(),i.dueDate()));
    }
    @Transactional(readOnly=true)
    public List<NotificationLogResponse> listRecentNotifications() {
        return logs.findTop50ByOrderBySentAtDesc().stream().map(n->new NotificationLogResponse(n.getId(),n.getInvoiceId(),
                n.getRecipientEmail(),n.getNotificationType(),n.getSubject(),n.getStatus(),n.getErrorMessage(),n.getSentAt())).toList();
    }
    private InvoiceResponse responseForId(Long id) {
        var i=em.find(com.bluemoon.modules.invoice.entity.Invoice.class,id);
        var lines=em.createQuery("select i from InvoiceItem i where i.invoice.id=:id order by i.id",com.bluemoon.modules.invoice.entity.InvoiceItem.class).setParameter("id",id).getResultList();
        return response(com.bluemoon.modules.invoice.dto.InvoiceResponse.from(i,lines,LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))));
    }
    private InvoiceResponse response(com.bluemoon.modules.invoice.dto.InvoiceResponse v) {
        var i=em.find(com.bluemoon.modules.invoice.entity.Invoice.class,Long.valueOf(v.id()));
        var total=new BigDecimal(v.totalAmount()); var state=InvoiceStatus.valueOf(v.status().name());
        return new InvoiceResponse(i.getId(),i.getFeePeriod().getId(),v.feePeriodName(),i.getFeePeriod().getMonth(),i.getFeePeriod().getYear(),
                i.getHousehold().getId(),i.getApartment().getId(),v.apartmentCodeSnapshot(),v.payerNameSnapshot(),i.getResponsibleUser().getEmail(),
                "BM"+v.feePeriodId()+"H"+v.householdId(),total,state==InvoiceStatus.PAID?total:BigDecimal.ZERO,
                v.overdue()?InvoiceStatus.OVERDUE:state,v.dueDate(),v.issuedAt(),null,
                v.items().stream().map(x->new InvoiceItemResponse(Long.valueOf(x.id()),Long.valueOf(x.feeTypeId()),x.feeNameSnapshot(),x.unitSnapshot(),
                        new BigDecimal(x.unitPriceSnapshot()),new BigDecimal(x.quantitySnapshot()),new BigDecimal(x.amount()),x.vehiclesSnapshot(),x.tierBreakdown())).toList());
    }
    private BusinessException error(String code,String message) { return new BusinessException(HttpStatus.CONFLICT,code,message,Map.of()); }
}
