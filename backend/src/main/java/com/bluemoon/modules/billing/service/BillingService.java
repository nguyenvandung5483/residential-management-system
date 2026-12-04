package com.bluemoon.modules.billing.service;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.billing.dto.*;
import com.bluemoon.modules.billing.entity.*;
import com.bluemoon.modules.billing.repository.InvoiceRepository;
import com.bluemoon.modules.billing.repository.NotificationLogRepository;
import com.bluemoon.modules.billing.repository.PaymentRepository;
import com.bluemoon.modules.fee.entity.CalculationMethod;
import com.bluemoon.modules.fee.entity.FeePeriod;
import com.bluemoon.modules.fee.entity.PeriodFeeItem;
import com.bluemoon.modules.fee.repository.FeePeriodRepository;
import com.bluemoon.modules.fee.repository.PeriodFeeItemRepository;
import com.bluemoon.modules.fee.service.FeePeriodPricingService;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.security.SessionUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class BillingService {
    private static final Pattern PAYMENT_CODE_PATTERN = Pattern.compile("BM\\d+H\\d+");

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final FeePeriodRepository feePeriodRepository;
    private final PeriodFeeItemRepository periodFeeItemRepository;
    private final FeePeriodPricingService feePeriodPricingService;
    private final HouseholdRepository householdRepository;
    private final VietQrService vietQrService;
    private final EmailNotificationService emailNotificationService;

    @Value("${bluemoon.payment.webhook-secret:bluemoon-dev-webhook-secret}")
    private String webhookSecret;

    public BillingService(InvoiceRepository invoiceRepository,
                          PaymentRepository paymentRepository,
                          NotificationLogRepository notificationLogRepository,
                          FeePeriodRepository feePeriodRepository,
                          PeriodFeeItemRepository periodFeeItemRepository,
                          FeePeriodPricingService feePeriodPricingService,
                          HouseholdRepository householdRepository,
                          VietQrService vietQrService,
                          EmailNotificationService emailNotificationService) {
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.notificationLogRepository = notificationLogRepository;
        this.feePeriodRepository = feePeriodRepository;
        this.periodFeeItemRepository = periodFeeItemRepository;
        this.feePeriodPricingService = feePeriodPricingService;
        this.householdRepository = householdRepository;
        this.vietQrService = vietQrService;
        this.emailNotificationService = emailNotificationService;
    }

    @Transactional
    public IssueInvoicesResponse issueInvoicesForPeriod(Long feePeriodId, SessionUser sessionUser) {
        FeePeriod period = feePeriodRepository.findById(feePeriodId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "FEE_PERIOD_NOT_FOUND", "Không tìm thấy đợt thu phí", java.util.Map.of()));

        List<PeriodFeeItem> feeItems = periodFeeItemRepository.findItems(feePeriodId);
        if (feeItems.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "NO_FEE_ITEMS", "Đợt thu chưa có khoản phí nào được áp dụng", java.util.Map.of());
        }

        feePeriodPricingService.lockForIssuance(sessionUser, feePeriodId);

        List<Household> activeHouseholds = householdRepository.findAll().stream()
                .filter(h -> h.getMoveOutDate() == null)
                .toList();

        int created = 0;
        int skipped = 0;
        int emailsQueued = 0;

        for (Household household : activeHouseholds) {
            if (invoiceRepository.existsByFeePeriodIdAndHouseholdId(feePeriodId, household.getId())) {
                skipped++;
                continue;
            }
            Apartment apartment = household.getApartment();
            Invoice invoice = new Invoice();
            invoice.setFeePeriod(period);
            invoice.setHousehold(household);
            invoice.setApartment(apartment);
            invoice.setPaymentCode("BM" + feePeriodId + "H" + household.getId());
            invoice.setDueDate(period.getDueDate());
            invoice.setStatus(InvoiceStatus.UNPAID);

            BigDecimal total = BigDecimal.ZERO;
            for (PeriodFeeItem pfi : feeItems) {
                BigDecimal qty = pfi.getFeeType().getCalculationMethod() == CalculationMethod.BY_AREA
                        ? apartment.getArea()
                        : BigDecimal.ONE;
                BigDecimal amount = pfi.getUnitPrice().multiply(qty).setScale(2, RoundingMode.HALF_UP);

                InvoiceItem item = new InvoiceItem();
                item.setFeeType(pfi.getFeeType());
                item.setFeeName(pfi.getFeeType().getName());
                item.setCalculationMethod(pfi.getFeeType().getCalculationMethod().name());
                item.setUnitPrice(pfi.getUnitPrice());
                item.setQuantity(qty);
                item.setAmount(amount);
                invoice.addItem(item);

                total = total.add(amount);
            }
            invoice.setTotalAmount(total);
            Invoice saved = invoiceRepository.save(invoice);
            created++;

            UserAccount user = household.getUser();
            if (user != null) {
                emailNotificationService.sendInvoiceIssuedEmail(
                        saved,
                        user.getEmail(),
                        user.getFullName(),
                        apartment.getCode(),
                        period.getName()
                );
                emailsQueued++;
            }
        }

        return new IssueInvoicesResponse(feePeriodId, created, skipped, emailsQueued);
    }

    @Transactional(readOnly = true)
    public PageResponse<InvoiceResponse> listInvoices(Long periodId, InvoiceStatus status, int page, int size) {
        Page<Invoice> result = invoiceRepository.searchInvoices(periodId, status, PageRequest.of(page, size));
        List<InvoiceResponse> items = result.getContent().stream().map(this::toResponse).toList();
        return new PageResponse<>(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> listMyInvoices(SessionUser sessionUser) {
        Household household = householdRepository.findByUserId(sessionUser.id())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND", "Không tìm thấy hộ gia đình của tài khoản", java.util.Map.of()));
        return invoiceRepository.findByHouseholdIdOrderByIssuedAtDescIdDesc(household.getId())
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getInvoice(Long id, SessionUser sessionUser) {
        Invoice invoice = invoiceRepository.findWithDetailsById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "INVOICE_NOT_FOUND", "Không tìm thấy hóa đơn", java.util.Map.of()));
        if ("RESIDENT".equals(sessionUser.role())) {
            Household household = householdRepository.findByUserId(sessionUser.id())
                    .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Không có quyền truy cập", java.util.Map.of()));
            if (!invoice.getHousehold().getId().equals(household.getId())) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Không có quyền truy cập hóa đơn này", java.util.Map.of());
            }
        }
        return toResponse(invoice);
    }

    @Transactional(readOnly = true)
    public PaymentQrResponse getPaymentQr(Long invoiceId, SessionUser sessionUser) {
        Invoice invoice = invoiceRepository.findWithDetailsById(invoiceId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "INVOICE_NOT_FOUND", "Không tìm thấy hóa đơn", java.util.Map.of()));
        if ("RESIDENT".equals(sessionUser.role())) {
            Household household = householdRepository.findByUserId(sessionUser.id())
                    .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Không có quyền truy cập", java.util.Map.of()));
            if (!invoice.getHousehold().getId().equals(household.getId())) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Không có quyền truy cập hóa đơn này", java.util.Map.of());
            }
        }
        return vietQrService.buildQrResponse(invoice);
    }

    @Transactional
    public InvoiceResponse confirmPaymentManual(Long invoiceId, ConfirmPaymentRequest request) {
        Invoice invoice = invoiceRepository.findWithDetailsById(invoiceId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "INVOICE_NOT_FOUND", "Không tìm thấy hóa đơn", java.util.Map.of()));
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "ALREADY_PAID", "Hóa đơn đã được thanh toán", java.util.Map.of());
        }
        BigDecimal remaining = invoice.getTotalAmount().subtract(invoice.getPaidAmount());
        PaymentMethod method = request != null && request.method() != null ? request.method() : PaymentMethod.BANK_QR;
        String txRef = request != null && request.transactionRef() != null && !request.transactionRef().isBlank()
                ? request.transactionRef()
                : "MANUAL-" + System.currentTimeMillis();

        return recordSuccessPayment(invoice, remaining, method, txRef, null);
    }

    @Transactional
    public InvoiceResponse handleBankWebhook(String secretHeader, PaymentWebhookRequest request) {
        if (webhookSecret != null && !webhookSecret.isBlank() && !webhookSecret.equals(secretHeader)) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_WEBHOOK_SECRET", "Webhook secret không hợp lệ", java.util.Map.of());
        }
        return processIncomingTransfer(request != null ? request.transactionRef() : null,
                request != null ? request.content() : null,
                request != null ? request.transferAmount() : null);
    }

    @Transactional
    public InvoiceResponse processIncomingTransfer(String transactionRef, String content, BigDecimal transferAmount) {
        if (content == null || transferAmount == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_WEBHOOK_PAYLOAD", "Thiếu thông tin giao dịch", java.util.Map.of());
        }
        if (transactionRef != null && !transactionRef.isBlank()
                && paymentRepository.existsByTransactionRefAndStatus(transactionRef, PaymentStatus.SUCCESS)) {
            return null;
        }

        Matcher matcher = PAYMENT_CODE_PATTERN.matcher(content.toUpperCase());
        if (!matcher.find()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "PAYMENT_CODE_NOT_FOUND", "Không tìm thấy mã thanh toán trong nội dung chuyển khoản", java.util.Map.of());
        }
        String paymentCode = matcher.group();
        Invoice invoice = invoiceRepository.findByPaymentCode(paymentCode)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "INVOICE_NOT_FOUND", "Không tìm thấy hóa đơn với mã " + paymentCode, java.util.Map.of()));

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            return toResponse(invoice);
        }
        if (transferAmount.compareTo(invoice.getTotalAmount().subtract(invoice.getPaidAmount())) < 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INSUFFICIENT_AMOUNT", "Số tiền chuyển khoản chưa đủ", java.util.Map.of());
        }

        return recordSuccessPayment(invoice, transferAmount, PaymentMethod.BANK_QR, transactionRef, content);
    }

    @Transactional(readOnly = true)
    public void sendReminder(Long invoiceId) {
        Invoice invoice = invoiceRepository.findWithDetailsById(invoiceId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "INVOICE_NOT_FOUND", "Không tìm thấy hóa đơn", java.util.Map.of()));
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "ALREADY_PAID", "Hóa đơn đã thanh toán", java.util.Map.of());
        }
        UserAccount user = invoice.getHousehold().getUser();
        if (user == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "NO_EMAIL", "Hộ gia đình chưa có tài khoản email", java.util.Map.of());
        }
        emailNotificationService.sendPaymentReminderEmail(
                invoice,
                user.getEmail(),
                user.getFullName(),
                invoice.getApartment().getCode(),
                invoice.getFeePeriod().getName()
        );
    }

    @Transactional(readOnly = true)
    public List<NotificationLogResponse> listRecentNotifications() {
        return notificationLogRepository.findTop50ByOrderBySentAtDesc().stream()
                .map(n -> new NotificationLogResponse(
                        n.getId(),
                        n.getInvoice() != null ? n.getInvoice().getId() : null,
                        n.getRecipientEmail(),
                        n.getNotificationType(),
                        n.getSubject(),
                        n.getStatus(),
                        n.getErrorMessage(),
                        n.getSentAt()
                ))
                .toList();
    }

    private InvoiceResponse recordSuccessPayment(Invoice invoice, BigDecimal amount, PaymentMethod method, String txRef, String rawPayload) {
        Payment payment = new Payment();
        payment.setInvoice(invoice);
        payment.setAmount(amount);
        payment.setMethod(method);
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setTransactionRef(txRef);
        payment.setRawPayload(rawPayload);
        payment.setPaidAt(Instant.now());
        paymentRepository.save(payment);

        invoice.setPaidAmount(invoice.getPaidAmount().add(amount));
        if (invoice.getPaidAmount().compareTo(invoice.getTotalAmount()) >= 0) {
            invoice.setStatus(InvoiceStatus.PAID);
            invoice.setPaidAt(Instant.now());
        }
        Invoice saved = invoiceRepository.save(invoice);

        UserAccount user = saved.getHousehold().getUser();
        if (user != null) {
            emailNotificationService.sendPaymentSuccessEmail(
                    saved,
                    user.getEmail(),
                    user.getFullName(),
                    saved.getApartment().getCode(),
                    saved.getFeePeriod().getName()
            );
        }
        return toResponse(saved);
    }

    private InvoiceResponse toResponse(Invoice inv) {
        UserAccount user = inv.getHousehold().getUser();
        List<InvoiceItemResponse> itemResponses = inv.getItems().stream()
                .map(it -> new InvoiceItemResponse(
                        it.getId(),
                        it.getFeeType().getId(),
                        it.getFeeName(),
                        it.getCalculationMethod(),
                        it.getUnitPrice(),
                        it.getQuantity(),
                        it.getAmount()
                ))
                .toList();
        return new InvoiceResponse(
                inv.getId(),
                inv.getFeePeriod().getId(),
                inv.getFeePeriod().getName(),
                inv.getFeePeriod().getMonth(),
                inv.getFeePeriod().getYear(),
                inv.getHousehold().getId(),
                inv.getApartment().getId(),
                inv.getApartment().getCode(),
                user != null ? user.getFullName() : "",
                user != null ? user.getEmail() : "",
                inv.getPaymentCode(),
                inv.getTotalAmount(),
                inv.getPaidAmount(),
                inv.getStatus(),
                inv.getDueDate(),
                inv.getIssuedAt(),
                inv.getPaidAt(),
                itemResponses
        );
    }
}
