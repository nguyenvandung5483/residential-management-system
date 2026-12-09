package com.bluemoon.modules.billing.service;

import com.bluemoon.modules.billing.entity.Invoice;
import com.bluemoon.modules.billing.entity.NotificationLog;
import com.bluemoon.modules.billing.entity.NotificationStatus;
import com.bluemoon.modules.billing.entity.NotificationType;
import com.bluemoon.modules.billing.repository.NotificationLogRepository;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import com.bluemoon.modules.invoice.service.InvoicePaymentEmail;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.web.util.HtmlUtils;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Service
public class EmailNotificationService {
    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final JavaMailSender mailSender;
    private final NotificationLogRepository logRepository;
    private final VietQrService vietQrService;

    @Value("${bluemoon.mail.enabled:false}")
    private boolean mailEnabled;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.bluemoon.config.IntegrationSettings settings;

    @Value("${spring.mail.username:}")
    private String fromEmail;

    @Value("${bluemoon.mail.from-name:Ban Quản Lý BlueMoon}")
    private String fromName;

    @Value("${bluemoon.app.frontend-url:http://127.0.0.1:5173}")
    private String frontendUrl;

    public EmailNotificationService(JavaMailSender mailSender,
                                    NotificationLogRepository logRepository,
                                    VietQrService vietQrService) {
        this.mailSender = mailSender;
        this.logRepository = logRepository;
        this.vietQrService = vietQrService;
    }

    /** Send only after the start transaction commits; failed/rolled-back starts send no email. */
    @Async
    public void sendPaymentRequestEmail(InvoicePaymentEmail email) {
        sendCollectionStartedEmail(email);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendCollectionStartedEmail(InvoicePaymentEmail email) {
        String subject = String.format("[BlueMoon] Thông báo thanh toán %s - Căn hộ %s - %s",
                email.periodName(), email.apartmentCode(), email.invoiceNo());
        String html = buildInvoiceHtml("Thông báo bắt đầu thu phí chung cư",
                HtmlUtils.htmlEscape(email.recipientName()), HtmlUtils.htmlEscape(email.apartmentCode()),
                HtmlUtils.htmlEscape(email.periodName()), email.amount(), email.dueDate().format(DATE_FMT),
                HtmlUtils.htmlEscape(email.invoiceNo()),
                "Đợt thu phí đã bắt đầu. Vui lòng đăng nhập BlueMoon, mở Hóa đơn của tôi để xem chi tiết và thanh toán trước hạn.");
        // Phase 12 invoices belong to a different model than the legacy billing log FK.
        // Keep the invoice number in the subject instead of attaching a legacy Invoice entity.
        sendAndLog(null, email.recipientEmail(), NotificationType.INVOICE_ISSUED, subject, html);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendDonationCampaignEmail(com.bluemoon.modules.donation.service.DonationCampaignEmail email) {
        String subject = "[BlueMoon] Thông báo quyên góp - " + email.name();
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; padding: 20px;">
                  <h2>Thông báo đóng góp tự nguyện</h2>
                  <p>Xin chào <strong>%s</strong>,</p>
                  <p>Ban quản lý thông báo đợt quyên góp <strong>%s</strong> (mã %s).</p>
                  <p>Mục đích: %s</p>
                  <p>Thời gian: %s – %s</p>
                  <p>Đóng góp hoàn toàn tự nguyện, không tạo công nợ. Vui lòng liên hệ ban quản lý để đóng góp.</p>
                  <a href="%s/donation-campaigns">Xem đợt đóng góp trên BlueMoon</a>
                </div>
                """.formatted(HtmlUtils.htmlEscape(email.recipientName() == null ? "Quý cư dân" : email.recipientName()),
                HtmlUtils.htmlEscape(email.name()), HtmlUtils.htmlEscape(email.code()), HtmlUtils.htmlEscape(email.purpose()),
                email.startsOn().format(DATE_FMT), email.endsOn().format(DATE_FMT), HtmlUtils.htmlEscape(frontendUrl));
        sendAndLog(null, email.recipientEmail(), NotificationType.DONATION_CAMPAIGN, subject, html);
    }

    @Async
    public void sendInvoiceIssuedEmail(Invoice invoice, String recipientEmail, String recipientName, String apartmentCode, String periodName) {
        String subject = String.format("[BlueMoon] Thông báo phí %s - Căn hộ %s", periodName, apartmentCode);
        String html = buildInvoiceHtml(
                "Thông báo phát hành hóa đơn phí chung cư",
                recipientName,
                apartmentCode,
                periodName,
                invoice.getTotalAmount(),
                invoice.getDueDate().format(DATE_FMT),
                invoice.getPaymentCode(),
                "Vui lòng đăng nhập vào hệ thống BlueMoon để xem chi tiết và quét mã QR thanh toán trước hạn."
        );
        sendAndLog(invoice, recipientEmail, NotificationType.INVOICE_ISSUED, subject, html);
    }

    @Async
    public void sendPaymentReminderEmail(Invoice invoice, String recipientEmail, String recipientName, String apartmentCode, String periodName) {
        String subject = String.format("[BlueMoon] Nhắc nhở thanh toán %s - Căn hộ %s", periodName, apartmentCode);
        BigDecimal remaining = invoice.getTotalAmount().subtract(invoice.getPaidAmount());
        String html = buildInvoiceHtml(
                "Nhắc nhở thanh toán hóa đơn chưa hoàn tất",
                recipientName,
                apartmentCode,
                periodName,
                remaining,
                invoice.getDueDate().format(DATE_FMT),
                invoice.getPaymentCode(),
                "Hóa đơn của căn hộ hiện chưa được thanh toán. Vui lòng đăng nhập vào hệ thống BlueMoon để xem mã QR và hoàn tất thanh toán."
        );
        sendAndLog(invoice, recipientEmail, NotificationType.PAYMENT_REMINDER, subject, html);
    }

    @Async
    public void sendPaymentSuccessEmail(Invoice invoice, String recipientEmail, String recipientName, String apartmentCode, String periodName) {
        String subject = String.format("[BlueMoon] Xác nhận thanh toán thành công %s - Căn hộ %s", periodName, apartmentCode);
        String html = String.format("""
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e2e8f0; border-radius: 8px;">
                  <h2 style="color: #059669; margin-top: 0;">Thanh toán thành công</h2>
                  <p>Xin chào <strong>%s</strong>,</p>
                  <p>Ban Quản Lý Chung Cư BlueMoon xác nhận đã nhận được khoản thanh toán cho căn hộ <strong>%s</strong> (%s).</p>
                  <table style="width: 100%%; border-collapse: collapse; margin: 16px 0;">
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;">Mã thanh toán:</td><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong>%s</strong></td></tr>
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;">Số tiền đã thanh toán:</td><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong>%s</strong></td></tr>
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;">Trạng thái:</td><td style="padding: 8px; border-bottom: 1px solid #eee;"><span style="color: #059669; font-weight: bold;">ĐÃ THANH TOÁN</span></td></tr>
                  </table>
                  <p style="color: #64748b; font-size: 13px;">Cảm ơn Quý cư dân đã đồng hành cùng BlueMoon.</p>
                </div>
                """, recipientName, apartmentCode, periodName, invoice.getPaymentCode(), formatVnd(invoice.getPaidAmount()));
        sendAndLog(invoice, recipientEmail, NotificationType.PAYMENT_SUCCESS, subject, html);
    }

    @Async
    public void sendDonationReceivedEmail(String txId, String content, BigDecimal amount) {
        String subject = String.format("[BlueMoon] Nhận quyên góp mới: +%s (%s)", formatVnd(amount), txId);
        String html = String.format("""
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e2e8f0; border-radius: 8px;">
                  <h2 style="color: #059669; margin-top: 0;">Nhận được khoản quyên góp mới</h2>
                  <p>Hệ thống vừa ghi nhận một giao dịch ủng hộ qua VietQR:</p>
                  <table style="width: 100%%; border-collapse: collapse; margin: 16px 0;">
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;">Mã giao dịch:</td><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong>%s</strong></td></tr>
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;">Số tiền:</td><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong style="color: #059669;">%s</strong></td></tr>
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;">Nội dung CK:</td><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong>%s</strong></td></tr>
                  </table>
                </div>
                """, txId, formatVnd(amount), content);
        sendAndLog(null, settings == null ? fromEmail : settings.value("mailUsername"), NotificationType.PAYMENT_SUCCESS, subject, html);
    }

    @Async
    public void sendPasswordResetEmail(String recipientEmail, String fullName, String resetLink) {
        String subject = "[BlueMoon] Yêu cầu đặt lại mật khẩu tài khoản";
        String html = String.format("""
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e2e8f0; border-radius: 8px;">
                  <h2 style="color: #1d4ed8; margin-top: 0;">Đặt lại mật khẩu BlueMoon</h2>
                  <p>Xin chào <strong>%s</strong>,</p>
                  <p>Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản của bạn. Vui lòng bấm vào nút bên dưới để tạo mật khẩu mới (link có hiệu lực trong 15 phút):</p>
                  <div style="text-align: center; margin: 24px 0;">
                    <a href="%s" style="display: inline-block; background-color: #2563eb; color: #ffffff; text-decoration: none; padding: 12px 24px; border-radius: 8px; font-weight: bold;">
                      Đặt lại mật khẩu
                    </a>
                  </div>
                  <p style="font-size: 12px; color: #64748b;">Nếu bạn không yêu cầu thay đổi mật khẩu, vui lòng bỏ qua email này.</p>
                </div>
                """, fullName != null ? fullName : "Quý cư dân", resetLink);
        sendAndLog(null, recipientEmail, NotificationType.PAYMENT_REMINDER, subject, html);
    }

    private void sendAndLog(Invoice invoice, String recipientEmail, NotificationType type, String subject, String htmlContent) {
        JavaMailSender sender = settings == null ? mailSender : settings.mailSender();
        String fromEmail = settings == null ? this.fromEmail : sender instanceof org.springframework.mail.javamail.JavaMailSenderImpl smtp ? smtp.getUsername() : this.fromEmail;
        String fromName = settings == null ? this.fromName : settings.value("mailFromName");
        boolean mailEnabled = settings == null ? this.mailEnabled : Boolean.parseBoolean(settings.value("mailEnabled"));
        NotificationLog entry = new NotificationLog();
        entry.setInvoice(invoice);
        entry.setRecipientEmail(recipientEmail != null ? recipientEmail : "");
        entry.setNotificationType(type);
        entry.setSubject(subject);

        if (recipientEmail == null || recipientEmail.isBlank()) {
            entry.setStatus(NotificationStatus.SKIPPED);
            entry.setErrorMessage("Hộ gia đình chưa có địa chỉ email");
            logRepository.save(entry);
            return;
        }
        if (!mailEnabled || fromEmail == null || fromEmail.isBlank()) {
            entry.setStatus(NotificationStatus.SKIPPED);
            entry.setErrorMessage("Chức năng gửi Gmail đang tắt (MAIL_ENABLED=false hoặc thiếu MAIL_USERNAME)");
            logRepository.save(entry);
            return;
        }

        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromEmail, fromName);
            helper.setTo(recipientEmail);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);
            sender.send(message);
            entry.setStatus(NotificationStatus.SENT);
        } catch (Exception ex) {
            log.warn("Failed to send email to {}: {}", recipientEmail, ex.getMessage());
            entry.setStatus(NotificationStatus.FAILED);
            entry.setErrorMessage(ex.getMessage());
        }
        logRepository.save(entry);
    }

    private String buildInvoiceHtml(String title, String recipientName, String apartmentCode, String periodName,
                                    BigDecimal amount, String dueDateStr, String paymentCode, String intro) {
        String loginUrl = frontendUrl + "/login";
        return String.format("""
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e2e8f0; border-radius: 8px;">
                  <h2 style="color: #1d4ed8; margin-top: 0;">%s</h2>
                  <p>Xin chào <strong>%s</strong>,</p>
                  <p>%s</p>
                  <table style="width: 100%%; border-collapse: collapse; margin: 16px 0;">
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;">Căn hộ:</td><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong>%s</strong></td></tr>
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;">Kỳ thu:</td><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong>%s</strong></td></tr>
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;">Số tiền cần thanh toán:</td><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong style="color: #dc2626;">%s</strong></td></tr>
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;">Hạn thanh toán:</td><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong>%s</strong></td></tr>
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;">Mã thanh toán:</td><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong>%s</strong></td></tr>
                  </table>
                  <div style="text-align: center; margin: 24px 0;">
                    <a href="%s" style="display: inline-block; background-color: #2563eb; color: #ffffff; text-decoration: none; padding: 12px 24px; border-radius: 8px; font-weight: bold;">
                      Đăng nhập BlueMoon để thanh toán
                    </a>
                  </div>
                </div>
                """, title, recipientName, intro, apartmentCode, periodName, formatVnd(amount), dueDateStr, paymentCode, loginUrl);
    }

    private String formatVnd(BigDecimal amount) {
        NumberFormat fmt = NumberFormat.getInstance(new Locale("vi", "VN"));
        return fmt.format(amount) + " đ";
    }
}
