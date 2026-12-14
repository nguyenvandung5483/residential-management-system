package com.bluemoon.modules.receipt.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.receipt.dto.CreateDonationReceiptCommand;
import com.bluemoon.modules.receipt.dto.CreateInvoiceReceiptCommand;
import com.bluemoon.modules.receipt.dto.ReceiptItemSnapshot;
import com.bluemoon.modules.receipt.dto.ReceiptResponse;
import com.bluemoon.modules.receipt.entity.PaymentMethod;
import com.bluemoon.modules.receipt.entity.Receipt;
import com.bluemoon.modules.receipt.entity.ReceiptType;
import com.bluemoon.modules.receipt.repository.ReceiptRepository;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.resident.service.ResidentValidator;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Shared receipt service invoked inside caller transactions by Phase 11-12 invoices and Phase 13 donations. */
@Service
public class ReceiptService {
    private static final Set<String> SORT_FIELDS = Set.of("paidAt", "amount", "receiptCode", "createdAt");
    private static final DateTimeFormatter CODE_MONTH_FMT =
            DateTimeFormatter.ofPattern("yyyyMM").withZone(ResidentValidator.VIETNAM_ZONE);
    private static final char[] CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final SecureRandom CODE_RANDOM = new SecureRandom();

    private final ReceiptRepository receipts;
    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final UserRepository users;

    public ReceiptService(
            ReceiptRepository receipts,
            HouseholdRepository households,
            ResidentRepository residents,
            UserRepository users) {
        this.receipts = receipts;
        this.households = households;
        this.residents = residents;
        this.users = users;
    }

    @Transactional
    public ReceiptResponse createInvoiceReceipt(CreateInvoiceReceiptCommand command) {
        if (command == null) {
            throw QueryUtils.invalid("receipt", "Thiếu thông tin tạo phiếu thu hóa đơn");
        }
        if (command.invoiceId() == null) {
            throw QueryUtils.invalid("invoiceId", "Phiếu thu hóa đơn bắt buộc có mã hóa đơn");
        }
        if (command.householdId() == null) {
            throw QueryUtils.invalid("householdId", "Thiếu hộ gia đình chịu trách nhiệm");
        }
        if (command.apartmentId() == null) {
            throw QueryUtils.invalid("apartmentId", "Thiếu căn hộ của hóa đơn");
        }
        if (command.payerUserId() == null) {
            throw QueryUtils.invalid("payerUserId", "Thiếu tài khoản cư dân chịu trách nhiệm trên hóa đơn");
        }
        if (command.amount() <= 0) {
            throw QueryUtils.invalid("amount", "Số tiền thu phải lớn hơn 0");
        }
        if (command.paymentMethod() == null) {
            throw QueryUtils.invalid("paymentMethod", "Vui lòng chọn phương thức thanh toán");
        }
        if (command.paymentMethod() == PaymentMethod.QR) {
            throw QueryUtils.invalid("paymentMethod", "Thanh toán QR phải đi qua PaymentCompletionService với mã giao dịch ngân hàng để chống ghi nhận trùng");
        }
        String title = requireBoundedText(command.titleSnapshot(), 200, "titleSnapshot",
                "Tiêu đề chứng từ không được để trống và tối đa 200 ký tự");
        String note = validateNote(command.note());
        String channel = validatePaymentChannel(
                command.paymentChannel(),
                command.paymentMethod() == PaymentMethod.CASH ? "CASH_COUNTER" : "QR_BANK_TRANSFER");

        Household household = households.findByIdForUpdate(command.householdId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND",
                        "Không tìm thấy hộ gia đình", Map.of("householdId", "Không tìm thấy hộ gia đình")));
        if (!Objects.equals(household.getApartment().getId(), command.apartmentId())) {
            throw QueryUtils.invalid("apartmentId", "Căn hộ không khớp với hộ gia đình trên hóa đơn");
        }
        if (receipts.findLockedByInvoiceId(command.invoiceId()).isPresent()) {
            throw new BusinessException(
                    HttpStatus.CONFLICT,
                    "RECEIPT_ALREADY_EXISTS",
                    "Hóa đơn này đã có phiếu thu hợp lệ",
                    Map.of("invoiceId", "Hóa đơn đã được thu trước đó"));
        }

        UserAccount payerUser = users.findById(command.payerUserId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND",
                        "Không tìm thấy tài khoản cư dân chịu trách nhiệm",
                        Map.of("payerUserId", "Không tìm thấy tài khoản cư dân")));
        if (payerUser.getRole() != Role.RESIDENT) {
            throw QueryUtils.invalid("payerUserId", "Người chịu trách nhiệm hóa đơn phải là tài khoản RESIDENT");
        }

        UserAccount confirmedBy = null;
        if (command.paymentMethod() == PaymentMethod.CASH) {
            if (command.confirmedByUserId() == null) {
                throw QueryUtils.invalid("confirmedByUserId", "Thu tiền mặt bắt buộc có nhân viên xác nhận");
            }
            confirmedBy = requireManagementAccount(command.confirmedByUserId());
        } else if (command.confirmedByUserId() != null) {
            confirmedBy = requireManagementAccount(command.confirmedByUserId());
        }

        String payerName = optionalOrDefault(command.payerNameSnapshot(), payerUser.getFullName(), 120,
                "payerNameSnapshot", "Tên người nộp tối đa 120 ký tự");
        String apartmentCode = optionalOrDefault(command.apartmentCodeSnapshot(), household.getApartment().getCode(), 32,
                "apartmentCodeSnapshot", "Mã căn hộ tối đa 32 ký tự");
        List<ReceiptItemSnapshot> items = normalizeItems(command.itemsSnapshot());
        Instant paidAt = resolvePaidAt(command.paidAt());
        String code = generateUniqueReceiptCode(paidAt);

        Receipt saved = receipts.saveAndFlush(new Receipt(
                code,
                ReceiptType.INVOICE,
                command.paymentMethod(),
                command.invoiceId(),
                null,
                household,
                household.getApartment(),
                payerUser,
                payerName,
                apartmentCode,
                title,
                items,
                command.amount(),
                confirmedBy,
                channel,
                paidAt,
                note, "receipt-" + code, null));
        return ReceiptResponse.from(saved);
    }

    @Transactional
    public ReceiptResponse createDonationReceipt(CreateDonationReceiptCommand command) {
        return createDonationReceipt(command, null);
    }

    @Transactional
    public ReceiptResponse createDonationReceipt(CreateDonationReceiptCommand command, String sourceTransactionId) {
        if (command == null) {
            throw QueryUtils.invalid("receipt", "Thiếu thông tin tạo phiếu thu đóng góp");
        }
        if (command.donationCampaignId() == null) {
            throw QueryUtils.invalid("donationCampaignId", "Phiếu đóng góp bắt buộc gắn đợt đóng góp");
        }
        if (command.householdId() == null) {
            throw QueryUtils.invalid("householdId", "Thiếu hộ gia đình đóng góp");
        }
        if (command.amount() <= 0) {
            throw QueryUtils.invalid("amount", "Số tiền đóng góp phải lớn hơn 0");
        }
        PaymentMethod method = command.paymentMethod();
        if (method != PaymentMethod.CASH && method != PaymentMethod.QR) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_PAYMENT_METHOD",
                    "Đóng góp tự nguyện chỉ hỗ trợ tiền mặt (CASH) hoặc chuyển khoản QR (QR)",
                    Map.of("paymentMethod", "Chỉ hỗ trợ phương thức tiền mặt (CASH) hoặc QR"));
        }
        UserAccount confirmedBy = null;
        if (method == PaymentMethod.CASH) {
            if (command.confirmedByUserId() == null) {
                throw QueryUtils.invalid("confirmedByUserId", "Thu đóng góp tiền mặt bắt buộc có nhân viên xác nhận");
            }
            confirmedBy = requireManagementAccount(command.confirmedByUserId());
        } else if (command.confirmedByUserId() != null) {
            confirmedBy = requireManagementAccount(command.confirmedByUserId());
        }

        String title = requireBoundedText(command.titleSnapshot(), 200, "titleSnapshot",
                "Tiêu đề chứng từ không được để trống và tối đa 200 ký tự");
        String note = validateNote(command.note());
        String channel = validatePaymentChannel(
                command.paymentChannel(),
                method == PaymentMethod.CASH ? "CASH_COUNTER" : "QR_BANK_TRANSFER");

        Household household = households.findByIdForUpdate(command.householdId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND",
                        "Không tìm thấy hộ gia đình", Map.of("householdId", "Không tìm thấy hộ gia đình")));

        var activeHead = residents.findFirstByHouseholdIdAndRelationshipAndActiveTrueOrderByIdAsc(
                household.getId(), Resident.HEAD_RELATIONSHIP);
        UserAccount payerUser = household.isResiding() ? household.getUser() : null;
        String payerName = activeHead
                .map(Resident::getFullName)
                .orElse(household.getUser().getFullName());

        List<ReceiptItemSnapshot> items = command.itemsSnapshot() != null && !command.itemsSnapshot().isEmpty()
                ? normalizeItems(command.itemsSnapshot())
                : List.of(new ReceiptItemSnapshot(title, "VND", "1 lần", null, command.amount()));
        Instant paidAt = resolvePaidAt(command.paidAt());
        String code = generateUniqueReceiptCode(paidAt);
        String resolvedSourceTxId = method == PaymentMethod.QR
                ? ((sourceTransactionId != null && !sourceTransactionId.isBlank())
                        ? sourceTransactionId.strip()
                        : "QR-" + code)
                : null;

        Receipt saved = receipts.saveAndFlush(new Receipt(
                code,
                ReceiptType.DONATION,
                method,
                null,
                command.donationCampaignId(),
                household,
                household.getApartment(),
                payerUser,
                payerName,
                household.getApartment().getCode(),
                title,
                items,
                command.amount(),
                confirmedBy,
                channel,
                paidAt,
                note, "receipt-" + code, resolvedSourceTxId));
        return ReceiptResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReceiptResponse> list(
            SessionUser actor,
            LocalDate fromDate,
            LocalDate toDate,
            String receiptType,
            String paymentMethod,
            Long householdId,
            Long donationCampaignId,
            Long invoiceId,
            String q,
            int page,
            int size,
            String sort) {
        UserAccount current = requireActiveAccountReadOnly(actor);
        Long scopedPayerUserId = null;
        if (current.getRole() == Role.RESIDENT) {
            if (householdId != null) {
                Household ownHousehold = households.findActiveByUserId(current.getId()).orElse(null);
                if (ownHousehold == null || !Objects.equals(ownHousehold.getId(), householdId)) {
                    throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                            "Bạn không có quyền truy cập phiếu thu của hộ gia đình khác", Map.of());
                }
            }
            scopedPayerUserId = current.getId();
        } else if (current.getRole() != Role.ADMIN && current.getRole() != Role.STAFF) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Không có quyền tra cứu phiếu thu", Map.of());
        }

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw QueryUtils.invalid("toDate", "Đến ngày không được nhỏ hơn từ ngày");
        }
        Instant paidFrom = fromDate == null ? null : fromDate.atStartOfDay(ResidentValidator.VIETNAM_ZONE).toInstant();
        Instant paidToExclusive = toDate == null ? null : toDate.plusDays(1).atStartOfDay(ResidentValidator.VIETNAM_ZONE).toInstant();

        ReceiptType typeFilter = QueryUtils.parseEnum(
                normalizeEnum(receiptType), ReceiptType.class, "receiptType",
                "Loại phiếu thu phải là INVOICE hoặc DONATION");
        PaymentMethod methodFilter = QueryUtils.parseEnum(
                normalizeEnum(paymentMethod), PaymentMethod.class, "paymentMethod",
                "Phương thức thanh toán phải là CASH hoặc QR");
        String pattern = QueryUtils.toLikePattern(q, 120, "q", "Từ khóa tìm kiếm tối đa 120 ký tự", false);
        var pageable = QueryUtils.pageRequest(page, size, sort, SORT_FIELDS);

        var result = receipts.search(
                scopedPayerUserId,
                paidFrom,
                paidToExclusive,
                typeFilter,
                methodFilter,
                householdId,
                donationCampaignId,
                invoiceId,
                pattern,
                pageable);
        return PageResponse.from(result.map(ReceiptResponse::from));
    }

    @Transactional(readOnly = true)
    public ReceiptResponse detail(SessionUser actor, Long id) {
        UserAccount current = requireActiveAccountReadOnly(actor);
        Receipt receipt = receipts.findDetailedById(id)
                .orElseThrow(ReceiptService::notFound);
        if (current.getRole() == Role.RESIDENT) {
            if (receipt.getPayerUser() == null || !Objects.equals(receipt.getPayerUser().getId(), current.getId())) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                        "Bạn không có quyền xem chứng từ này", Map.of());
            }
        } else if (current.getRole() != Role.ADMIN && current.getRole() != Role.STAFF) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Không có quyền xem chứng từ", Map.of());
        }
        return ReceiptResponse.from(receipt);
    }

    private UserAccount requireManagementAccount(Long userId) {
        UserAccount account = users.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND",
                        "Không tìm thấy nhân viên xác nhận", Map.of("confirmedByUserId", "Không tìm thấy tài khoản xác nhận")));
        if (!account.isActive() || (account.getRole() != Role.ADMIN && account.getRole() != Role.STAFF)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Chỉ tài khoản ADMIN hoặc STAFF đang hoạt động mới được xác nhận thu", Map.of());
        }
        return account;
    }

    private UserAccount requireActiveAccountReadOnly(SessionUser actor) {
        if (actor == null) {
            throw expired();
        }
        UserAccount current = users.findById(actor.id()).orElseThrow(ReceiptService::expired);
        if (!current.isActive() || current.getAuthVersion() != actor.authVersion()) {
            throw expired();
        }
        return current;
    }

    private String generateUniqueReceiptCode(Instant paidAt) {
        String monthPart = CODE_MONTH_FMT.format(paidAt);
        for (int attempt = 0; attempt < 16; attempt++) {
            StringBuilder sb = new StringBuilder(16);
            sb.append("PT-").append(monthPart).append('-');
            for (int i = 0; i < 6; i++) {
                sb.append(CODE_ALPHABET[CODE_RANDOM.nextInt(CODE_ALPHABET.length)]);
            }
            String candidate = sb.toString();
            if (!receipts.existsByReceiptCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not allocate a unique receipt code");
    }

    private static List<ReceiptItemSnapshot> normalizeItems(List<ReceiptItemSnapshot> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<ReceiptItemSnapshot> normalized = new ArrayList<>(raw.size());
        for (int i = 0; i < raw.size(); i++) {
            ReceiptItemSnapshot item = raw.get(i);
            if (item == null || item.name() == null || item.name().isBlank()) {
                throw QueryUtils.invalid("itemsSnapshot[" + i + "].name", "Tên dòng khoản thu không được để trống");
            }
            if (item.amount() <= 0) {
                throw QueryUtils.invalid("itemsSnapshot[" + i + "].amount", "Thành tiền dòng khoản thu phải lớn hơn 0");
            }
            normalized.add(new ReceiptItemSnapshot(
                    item.name().strip(),
                    QueryUtils.optional(item.unit()),
                    QueryUtils.optional(item.quantity()),
                    item.unitPrice(),
                    item.amount()));
        }
        return List.copyOf(normalized);
    }

    private static String validatePaymentChannel(String value, String fallback) {
        String normalized = QueryUtils.optional(value);
        if (normalized == null) {
            return fallback;
        }
        if (normalized.length() > 64) {
            throw QueryUtils.invalid("paymentChannel", "Kênh thanh toán tối đa 64 ký tự");
        }
        String upper = normalized.toUpperCase(Locale.ROOT);
        if (upper.contains("PENDING") || upper.contains("MISMATCH") || upper.contains("FAILED")) {
            throw QueryUtils.invalid("paymentChannel",
                    "Không được phát hành phiếu thu cho giao dịch đang chờ hoặc ngoại lệ đối soát");
        }
        return normalized;
    }

    private static String requireBoundedText(String value, int maxLength, String field, String message) {
        String trimmed = QueryUtils.optional(value);
        if (trimmed == null || trimmed.length() > maxLength) {
            throw QueryUtils.invalid(field, message);
        }
        return trimmed;
    }

    private static String optionalOrDefault(String value, String fallback, int maxLength, String field, String message) {
        String trimmed = QueryUtils.optional(value);
        String resolved = trimmed != null ? trimmed : QueryUtils.optional(fallback);
        if (resolved == null || resolved.length() > maxLength) {
            throw QueryUtils.invalid(field, message);
        }
        return resolved;
    }

    private static String validateNote(String note) {
        String trimmed = QueryUtils.optional(note);
        if (trimmed != null && trimmed.length() > 500) {
            throw QueryUtils.invalid("note", "Ghi chú tối đa 500 ký tự");
        }
        return trimmed;
    }

    private static Instant resolvePaidAt(Instant paidAt) {
        return (paidAt != null ? paidAt : Instant.now()).truncatedTo(ChronoUnit.MICROS);
    }

    private static String normalizeEnum(String value) {
        return value == null || value.isBlank() ? null : value.strip().toUpperCase(Locale.ROOT);
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "RECEIPT_NOT_FOUND",
                "Không tìm thấy phiếu thu", Map.of());
    }

    private static BusinessException expired() {
        return new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                "Thông tin đăng nhập đã thay đổi. Vui lòng đăng nhập lại", Map.of());
    }
}
