package com.bluemoon.modules.donation.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.config.IntegrationSettings;
import com.bluemoon.modules.billing.service.VietQrService;
import com.bluemoon.modules.donation.dto.CampaignRequest;
import com.bluemoon.modules.donation.dto.CampaignResponse;
import com.bluemoon.modules.donation.dto.DonationQrConfirmRequest;
import com.bluemoon.modules.donation.dto.DonationQrResponse;
import com.bluemoon.modules.donation.dto.DonationRequest;
import com.bluemoon.modules.donation.dto.DonationStatistics;
import com.bluemoon.modules.donation.entity.CampaignStatus;
import com.bluemoon.modules.donation.entity.DonationCampaign;
import com.bluemoon.modules.donation.repository.DonationCampaignRepository;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.receipt.dto.CreateDonationReceiptCommand;
import com.bluemoon.modules.receipt.dto.ReceiptItemSnapshot;
import com.bluemoon.modules.receipt.dto.ReceiptResponse;
import com.bluemoon.modules.receipt.entity.PaymentMethod;
import com.bluemoon.modules.receipt.repository.ReceiptRepository;
import com.bluemoon.modules.receipt.service.ReceiptService;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Service quản lý đợt đóng góp tự nguyện, ghi nhận thu tiền mặt/QR và thống kê thực thu. */
@Service
public class DonationCampaignService {
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final DonationCampaignRepository campaigns;
    private final UserRepository users;
    private final HouseholdRepository households;
    private final ReceiptService receipts;
    private final ReceiptRepository receiptRows;
    private final org.springframework.context.ApplicationEventPublisher events;
    private final IntegrationSettings integrationSettings;
    private final VietQrService vietQrService;
    private final boolean devProfile;
    private final String qrMode;

    public DonationCampaignService(
            DonationCampaignRepository campaigns,
            UserRepository users,
            HouseholdRepository households,
            ReceiptService receipts,
            ReceiptRepository receiptRows, org.springframework.context.ApplicationEventPublisher events) {
        this(campaigns, users, households, receipts, receiptRows, events, null, null, null, "mock");
    }

    @Autowired
    public DonationCampaignService(
            DonationCampaignRepository campaigns,
            UserRepository users,
            HouseholdRepository households,
            ReceiptService receipts,
            ReceiptRepository receiptRows,
            org.springframework.context.ApplicationEventPublisher events,
            IntegrationSettings integrationSettings,
            VietQrService vietQrService,
            Environment environment,
            @Value("${app.payment.qr.mode:mock}") String qrMode) {
        this.campaigns = campaigns;
        this.users = users;
        this.households = households;
        this.receipts = receipts;
        this.receiptRows = receiptRows;
        this.events = events;
        this.integrationSettings = integrationSettings;
        this.vietQrService = vietQrService;
        this.devProfile = environment != null && environment.acceptsProfiles(Profiles.of("dev"));
        this.qrMode = qrMode;
    }

 @Transactional public int notifyResidents(SessionUser actor,long id){
  management(actor);
  DonationCampaign c=campaigns.findLockedById(id).orElseThrow(DonationCampaignService::missing);
  if(c.getStatus()!=CampaignStatus.OPEN||today().isAfter(c.getEndsOn()))throw conflict("Chỉ gửi thông báo cho đợt đang mở và chưa hết hạn");
  int queued=0;
  Set<String> recipients=new java.util.HashSet<>();
  for(UserAccount user:users.findByRoleAndActiveTrue(Role.RESIDENT)){
   String email=user.getEmail();
   if(email==null||email.isBlank()||!recipients.add(email.strip().toLowerCase(Locale.ROOT)))continue;
   events.publishEvent(new DonationCampaignEmail(email.strip(),user.getFullName(),c.getCode(),c.getName(),c.getPurpose(),c.getStartsOn(),c.getEndsOn()));
   queued++;
  }
  return queued;
 }

    @Transactional(readOnly = true)
    public DonationStatistics statistics(SessionUser actor, long campaignId) {
        management(actor);
        if (!campaigns.existsById(campaignId)) {
            throw missing();
        }
        ReceiptRepository.DonationStatisticsRow row = receiptRows.donationStatistics(campaignId);
        if (row == null) {
            return new DonationStatistics(0L, 0L, 0L);
        }
        long totalAmount = row.getTotalAmount() == null ? 0L : row.getTotalAmount().longValue();
        return new DonationStatistics(totalAmount, row.getHouseholdCount(), row.getReceiptCount());
    }

    @Transactional(readOnly = true)
    public PageResponse<ReceiptResponse> donations(
            SessionUser actor, long campaignId, Long householdId, String q, int page, int size) {
        requireActor(actor);
        if (!campaigns.existsById(campaignId)) {
            throw missing();
        }
        return receipts.list(
                actor, null, null, "DONATION", null, householdId, campaignId, null, q, page, size, "paidAt,desc");
    }

    @Transactional(readOnly = true)
    public PageResponse<CampaignResponse> list(
            SessionUser actor, String status, String q, int page, int size) {
        UserAccount current = requireActor(actor);
        CampaignStatus requestedStatus = QueryUtils.parseEnum(
                status == null || status.isBlank() ? null : status.strip().toUpperCase(Locale.ROOT),
                CampaignStatus.class,
                "status",
                "Trạng thái đợt phải là OPEN hoặc CLOSED");
        var pageable = QueryUtils.pageRequest(
                page, size, "startsOn,desc", Set.of("startsOn", "endsOn", "name", "createdAt"));

        CampaignStatus effectiveStatus = requestedStatus;
        if (current.getRole() == Role.RESIDENT) {
            if (requestedStatus == CampaignStatus.CLOSED) {
                return PageResponse.from(Page.empty(pageable));
            }
            effectiveStatus = CampaignStatus.OPEN;
        }
        String pattern = QueryUtils.toLikePattern(q, 120, "q", "Từ khóa tối đa 120 ký tự", false);
        var result = campaigns.search(effectiveStatus, pattern, pageable);
        return PageResponse.from(result.map(CampaignResponse::from));
    }

    @Transactional
    public CampaignResponse create(SessionUser actor, CampaignRequest req) {
        UserAccount user = management(actor);
        validate(req);
        String code = resolveCreateCode(req.code());
        return CampaignResponse.from(campaigns.saveAndFlush(new DonationCampaign(
                code, req.name().strip(), req.purpose().strip(), req.startsOn(), req.endsOn(), user)));
    }

    @Transactional
    public CampaignResponse update(SessionUser actor, long id, CampaignRequest req) {
        management(actor);
        validate(req);
        DonationCampaign c = campaigns.findLockedById(id).orElseThrow(DonationCampaignService::missing);
        if (c.getStatus() != CampaignStatus.OPEN) {
            throw conflict("Chỉ được sửa đợt đang mở (OPEN)");
        }
        LocalDate today = today();
        if (today.isBefore(c.getStartsOn()) && req.startsOn().isBefore(today)) {
            throw QueryUtils.invalid("startsOn", "Ngày bắt đầu không được ở quá khứ");
        }
        c.edit(req.name().strip(), req.purpose().strip(), req.startsOn(), req.endsOn());
        return CampaignResponse.from(c);
    }

    @Transactional
    public CampaignResponse close(SessionUser actor, long id) {
        management(actor);
        DonationCampaign c = campaigns.findLockedById(id).orElseThrow(DonationCampaignService::missing);
        c.close();
        return CampaignResponse.from(c);
    }

    @Transactional
    public ReceiptResponse donate(SessionUser actor, long campaignId, DonationRequest req) {
        UserAccount staff = management(actor);
        if (req == null || req.householdId() == null) {
            throw QueryUtils.invalid("householdId", "Vui lòng chọn hộ gia đình đóng góp");
        }
        if (req.amount() == null || req.amount() <= 0) {
            throw QueryUtils.invalid("amount", "Số tiền phải lớn hơn 0");
        }
        if (req.note() != null && req.note().length() > 500) {
            throw QueryUtils.invalid("note", "Ghi chú tối đa 500 ký tự");
        }
        PaymentMethod method = req.paymentMethod() != null ? req.paymentMethod() : PaymentMethod.CASH;
        if (method != PaymentMethod.CASH && method != PaymentMethod.QR) {
            throw QueryUtils.invalid("paymentMethod", "Phương thức đóng góp phải là CASH hoặc QR");
        }
        DonationCampaign c = campaigns.findLockedById(campaignId).orElseThrow(DonationCampaignService::missing);
        LocalDate today = today();
        if (c.getStatus() != CampaignStatus.OPEN || today.isBefore(c.getStartsOn()) || today.isAfter(c.getEndsOn())) {
            throw conflict("Đợt đóng góp chưa mở, đã hết hạn hoặc đã đóng");
        }
        Household h = households.findByIdForUpdate(req.householdId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND",
                        "Không tìm thấy hộ gia đình", Map.of("householdId", "Không tìm thấy hộ gia đình")));
        if (!h.isResiding()) {
            throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_MOVED_OUT",
                    "Hộ gia đình đã chuyển đi, không thể ghi nhận đóng góp mới",
                    Map.of("householdId", "Hộ gia đình đã chuyển đi"));
        }
        String title = c.getName();
        String channel = method == PaymentMethod.QR ? "QR_BANK_TRANSFER" : "CASH_COUNTER";
        return receipts.createDonationReceipt(new CreateDonationReceiptCommand(
                c.getId(),
                h.getId(),
                title,
                List.of(new ReceiptItemSnapshot(title, "VND", "1 lần", null, req.amount())),
                req.amount(),
                method,
                staff.getId(),
                channel,
                null,
                req.note()));
    }

    @Transactional(readOnly = true)
    public DonationQrResponse qrInfo(SessionUser actor, long campaignId, Long householdId, long amount) {
        UserAccount current = requireActor(actor);
        if (amount <= 0) {
            throw QueryUtils.invalid("amount", "Số tiền đóng góp phải lớn hơn 0");
        }
        DonationCampaign c = campaigns.findById(campaignId).orElseThrow(DonationCampaignService::missing);
        LocalDate today = today();
        if (c.getStatus() != CampaignStatus.OPEN || today.isBefore(c.getStartsOn()) || today.isAfter(c.getEndsOn())) {
            throw conflict("Đợt đóng góp chưa mở, đã hết hạn hoặc đã đóng");
        }
        Household target = resolveTargetHousehold(current, householdId);
        String aptCode = target.getApartment().getCode();
        String transferContent = "UNG HO " + c.getId() + " " + aptCode;
        String bankId = integrationSettings == null ? "" : integrationSettings.value("bankId");
        String accountNo = integrationSettings == null ? "" : integrationSettings.value("accountNo");
        String accountName = integrationSettings == null ? "" : integrationSettings.value("accountName");
        String qrUrl = (vietQrService != null && !bankId.isBlank() && !accountNo.isBlank())
                ? vietQrService.buildQrImageUrl(amount, transferContent)
                : "";
        String mockPayload = "BLUEMOON-DONATION://CAMPAIGN/" + c.getId() + "/HOUSEHOLD/" + target.getId() + "/" + amount;
        return new DonationQrResponse(
                Long.toString(c.getId()),
                c.getCode(),
                c.getName(),
                Long.toString(target.getId()),
                aptCode,
                bankId,
                accountNo,
                accountName,
                amount,
                transferContent,
                qrUrl,
                mockPayload,
                mockEnabled());
    }

    @Transactional
    public ReceiptResponse mockQrSettle(SessionUser actor, long campaignId, DonationQrConfirmRequest req) {
        if (!mockEnabled()) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "QR_PROVIDER_NOT_CONFIGURED",
                    "Chỉ hỗ trợ mô phỏng thanh toán QR ở môi trường dev", Map.of());
        }
        UserAccount current = requireActor(actor);
        if (req == null || req.amount() == null || req.amount() <= 0) {
            throw QueryUtils.invalid("amount", "Số tiền đóng góp phải lớn hơn 0");
        }
        if (req.note() != null && req.note().length() > 500) {
            throw QueryUtils.invalid("note", "Ghi chú tối đa 500 ký tự");
        }
        DonationCampaign c = campaigns.findLockedById(campaignId).orElseThrow(DonationCampaignService::missing);
        LocalDate today = today();
        if (c.getStatus() != CampaignStatus.OPEN || today.isBefore(c.getStartsOn()) || today.isAfter(c.getEndsOn())) {
            throw conflict("Đợt đóng góp chưa mở, đã hết hạn hoặc đã đóng");
        }
        Household target = resolveTargetHousehold(current, req.householdId());
        Household locked = households.findByIdForUpdate(target.getId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND",
                        "Không tìm thấy hộ gia đình", Map.of("householdId", "Không tìm thấy hộ gia đình")));
        if (!locked.isResiding()) {
            throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_MOVED_OUT",
                    "Hộ gia đình đã chuyển đi, không thể ghi nhận đóng góp mới",
                    Map.of("householdId", "Hộ gia đình đã chuyển đi"));
        }
        Long confirmedBy = (current.getRole() == Role.ADMIN || current.getRole() == Role.STAFF) ? current.getId() : null;
        String title = c.getName();
        return receipts.createDonationReceipt(new CreateDonationReceiptCommand(
                c.getId(),
                locked.getId(),
                title,
                List.of(new ReceiptItemSnapshot(title, "VND", "1 lần", null, req.amount())),
                req.amount(),
                PaymentMethod.QR,
                confirmedBy,
                "MOCK_QR",
                null,
                req.note()));
    }

    private boolean mockEnabled() {
        return devProfile && "mock".equalsIgnoreCase(qrMode);
    }

    private Household resolveTargetHousehold(UserAccount current, Long requestedHouseholdId) {
        if (current.getRole() == Role.RESIDENT) {
            Household own = households.findActiveByUserId(current.getId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_MOVED_OUT",
                            "Chỉ hộ gia đình đang cư trú mới có thể tạo mã QR đóng góp", Map.of()));
            if (requestedHouseholdId != null && !requestedHouseholdId.equals(own.getId())) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                        "Bạn không có quyền tạo mã QR cho hộ gia đình khác", Map.of());
            }
            return own;
        }
        if (requestedHouseholdId == null) {
            throw QueryUtils.invalid("householdId", "Vui lòng chọn hộ gia đình đóng góp");
        }
        Household h = households.findByIdWithDetails(requestedHouseholdId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND",
                        "Không tìm thấy hộ gia đình", Map.of("householdId", "Không tìm thấy hộ gia đình")));
        if (!h.isResiding()) {
            throw new BusinessException(HttpStatus.CONFLICT, "HOUSEHOLD_MOVED_OUT",
                    "Hộ gia đình đã chuyển đi, không thể tạo mã QR đóng góp",
                    Map.of("householdId", "Hộ gia đình đã chuyển đi"));
        }
        return h;
    }

    private String resolveCreateCode(String requestedCode) {
        String normalized = QueryUtils.optional(requestedCode);
        if (normalized == null) {
            return generateCode();
        }
        String upper = normalized.toUpperCase(Locale.ROOT);
        if (upper.length() > 32) {
            throw QueryUtils.invalid("code", "Mã đợt đóng góp tối đa 32 ký tự");
        }
        if (campaigns.existsByCodeIgnoreCase(upper)) {
            throw new BusinessException(
                    HttpStatus.CONFLICT,
                    "CAMPAIGN_CODE_TAKEN",
                    "Mã đợt đóng góp đã tồn tại",
                    Map.of("code", "Mã đợt đóng góp đã được sử dụng"));
        }
        return upper;
    }

    private static void validate(CampaignRequest r) {
        if (r == null) {
            throw QueryUtils.invalid("campaign", "Thiếu thông tin đợt đóng góp");
        }
        if (r.name() == null || r.name().isBlank() || r.name().strip().length() > 150) {
            throw QueryUtils.invalid("name", "Tên đợt bắt buộc, tối đa 150 ký tự");
        }
        if (r.purpose() == null || r.purpose().isBlank() || r.purpose().strip().length() > 500) {
            throw QueryUtils.invalid("purpose", "Mục đích bắt buộc, tối đa 500 ký tự");
        }
        if (r.startsOn() == null || r.endsOn() == null || r.endsOn().isBefore(r.startsOn())) {
            throw QueryUtils.invalid("endsOn", "Ngày kết thúc không được trước ngày bắt đầu");
        }
    }

    private UserAccount management(SessionUser actor) {
        UserAccount user = requireActor(actor);
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.STAFF) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Không có quyền quản lý đợt đóng góp", Map.of());
        }
        return user;
    }

    private UserAccount requireActor(SessionUser actor) {
        if (actor == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Vui lòng đăng nhập lại", Map.of());
        }
        return users.findById(actor.id())
                .filter(u -> u.isActive() && u.getAuthVersion() == actor.authVersion())
                .orElseThrow(() -> new BusinessException(
                        HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Vui lòng đăng nhập lại", Map.of()));
    }

    private static LocalDate today() {
        return LocalDate.now(VN_ZONE);
    }

    private static String generateCode() {
        return "DG" + today().getYear() + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
    }

    private static BusinessException missing() {
        return new BusinessException(HttpStatus.NOT_FOUND, "CAMPAIGN_NOT_FOUND", "Không tìm thấy đợt đóng góp", Map.of());
    }

    private static BusinessException conflict(String message) {
        return new BusinessException(HttpStatus.CONFLICT, "CAMPAIGN_NOT_OPEN", message, Map.of());
    }
}
