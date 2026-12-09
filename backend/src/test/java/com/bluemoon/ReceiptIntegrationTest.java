package com.bluemoon;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.receipt.dto.CompleteInvoicePaymentCommand;
import com.bluemoon.modules.receipt.dto.CreateDonationReceiptCommand;
import com.bluemoon.modules.receipt.dto.CreateInvoiceReceiptCommand;
import com.bluemoon.modules.receipt.dto.ReceiptItemSnapshot;
import com.bluemoon.modules.receipt.dto.ReceiptResponse;
import com.bluemoon.modules.receipt.entity.PaymentMethod;
import com.bluemoon.modules.receipt.service.PaymentCompletionService;
import com.bluemoon.modules.receipt.service.ReceiptService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class ReceiptIntegrationTest {
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final AtomicLong IDENTITY_SEQ =
            new AtomicLong((System.currentTimeMillis() % 7_000_000_000L) + 2_000_000_000L);
    private static final AtomicLong SOURCE_SEQ =
            new AtomicLong((System.currentTimeMillis() % 1_000_000L) + 700_000L);
    private static final AtomicInteger PERIOD_OFFSET = new AtomicInteger(0);

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired ReceiptService receiptService;
    @Autowired PaymentCompletionService paymentCompletionService;
    @Autowired PlatformTransactionManager transactionManager;

    String prefix;
    MockHttpSession admin;
    MockHttpSession staff;
    Long adminId;
    Long staffId;
    Long serviceFeeTypeId;

    @BeforeEach
    void setup() throws Exception {
        prefix = "P14" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        admin = login("test_admin", "Admin-Test-Only-2026");
        staff = login("test_staff", "Staff-Test-Only-2026");
        adminId = jdbc.queryForObject("select id from users where username='test_admin'", Long.class);
        staffId = jdbc.queryForObject("select id from users where username='test_staff'", Long.class);
        List<Long> existingTypes = jdbc.queryForList("select id from fee_types where code='SERVICE'", Long.class);
        if (existingTypes.isEmpty()) {
            jdbc.update("insert into fee_types(code,name) values('SERVICE', ?)", prefix + " Service");
            serviceFeeTypeId = jdbc.queryForObject("select id from fee_types where name=?", Long.class, prefix + " Service");
        } else {
            serviceFeeTypeId = existingTypes.get(0);
        }
    }

    @AfterEach
    void cleanup() {
        jdbc.update("delete r from receipts r join apartments a on a.id=r.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete from donation_campaigns where code like ?", prefix + "%");
        jdbc.update("delete ii from invoice_items ii join invoices i on i.id=ii.invoice_id join apartments a on a.id=i.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete i from invoices i join apartments a on a.id=i.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete from fee_periods where name like ?", prefix + "%");
        jdbc.update("delete from fee_types where name like ?", prefix + "%");
        jdbc.update("delete rr from residence_registrations rr join households h on rr.household_id=h.id join apartments a on a.id=h.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete e from residence_events e join households h on e.household_id=h.id join apartments a on a.id=h.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete e from residence_events e join apartments a on a.id=e.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete q from residence_requests q join households h on q.household_id=h.id join apartments a on a.id=h.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete r from residents r join households h on h.id=r.household_id join apartments a on a.id=h.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete h from households h join apartments a on a.id=h.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete from apartments where code like ?", prefix + "%");
        jdbc.update("delete from users where username like ?", prefix + "%");
    }

    Long createInvoiceForReceipt(
            Long apartmentId, Long householdId, Long responsibleUserId, String aptCode, String payerName, long totalAmount) {
        int offset = PERIOD_OFFSET.incrementAndGet();
        int year = 2080 + (offset / 12);
        int month = (offset % 12) + 1;
        String periodName = prefix + " Period " + offset;
        jdbc.update(
                "insert into fee_periods(year,month,name,created_by,due_date,expected_end_date) values(?,?,?,?,?,?)",
                year, month, periodName, adminId, LocalDate.of(year, month, 15), LocalDate.of(year, month, 28));
        Long feePeriodId = jdbc.queryForObject("select id from fee_periods where name=?", Long.class, periodName);
        String invoiceNo = "INV-" + prefix + "-" + offset;
        jdbc.update(
                "insert into invoices(invoice_no,apartment_id,household_id,fee_period_id,responsible_user_id,apartment_code_snapshot,apartment_area_snapshot,payer_name_snapshot,total_amount,issued_by,issued_at) values(?,?,?,?,?,?,80.00,?,?,?,UTC_TIMESTAMP(6))",
                invoiceNo, apartmentId, householdId, feePeriodId, responsibleUserId, aptCode, payerName, totalAmount, adminId);
        Long invoiceId = jdbc.queryForObject("select id from invoices where invoice_no=?", Long.class, invoiceNo);
        long unitPrice = totalAmount / 80L;
        jdbc.update(
                "insert into invoice_items(invoice_id,fee_type_id,fee_name_snapshot,unit_snapshot,area_snapshot,unit_price_snapshot,amount) values(?,?,'Phí dịch vụ','VND/M2/MONTH',80.00,?,?)",
                invoiceId, serviceFeeTypeId, BigDecimal.valueOf(unitPrice), BigDecimal.valueOf(totalAmount));
        return invoiceId;
    }

    Long createDonationCampaignForReceipt(String suffix) {
        String code = (prefix + suffix).substring(0, Math.min(32, (prefix + suffix).length()));
        LocalDate today = LocalDate.now(VN_ZONE);
        jdbc.update(
                "insert into donation_campaigns(code,name,purpose,starts_on,ends_on,status,created_by) values(?,?,?,?,?,'OPEN',?)",
                code, "Đợt đóng góp " + suffix, "Mục đích kiểm thử " + suffix,
                today.minusDays(5), today.plusDays(15), adminId);
        return jdbc.queryForObject("select id from donation_campaigns where code=?", Long.class, code);
    }

    String nextIdentity() {
        return String.format("08%010d", IDENTITY_SEQ.incrementAndGet() % 10_000_000_000L);
    }

    void seedInvoice(Long invoiceId, Long householdId, Long apartmentId, Long payerUserId, long amount) {
        long periodId = 5_000_000_000_000L + invoiceId;
        int year = 9000;
        int month = 1;
        while (jdbc.queryForObject("select count(*) from fee_periods where year=? and month=?", Integer.class, year, month) > 0) {
            month++;
            if (month > 12) { month = 1; year--; }
        }
        jdbc.update("""
                insert into fee_periods(id,year,month,name,created_by,due_date,expected_end_date)
                values(?,?,?,?,?,'2099-01-20','2099-01-31')
                """, periodId, year, month, prefix + "TEST-RECEIPT-PERIOD-" + invoiceId, staffId);
        var apartment = jdbc.queryForMap("select code,area from apartments where id=?", apartmentId);
        jdbc.update("""
                insert into invoices(id,invoice_no,apartment_id,household_id,fee_period_id,responsible_user_id,
                    apartment_code_snapshot,apartment_area_snapshot,payer_name_snapshot,total_amount,status,
                    issued_by,issued_at)
                values(?,?,?,?,?,?,?,?,?,?,'UNPAID',?,UTC_TIMESTAMP(6))
                """, invoiceId, prefix + "INV" + invoiceId, apartmentId, householdId, periodId, payerUserId,
                apartment.get("code"), apartment.get("area"), "Test receipt payer", amount, staffId);
    }

    void seedDonationCampaign(Long campaignId) {
        jdbc.update("""
                insert into donation_campaigns(id,code,name,purpose,starts_on,ends_on,created_by)
                values(?,?,?,'Receipt integration test','2026-01-01','9999-12-31',?)
                """, campaignId, prefix + "DC" + campaignId, "Test donation campaign", adminId);
    }

    MockHttpSession login(String username, String password) throws Exception {
        var initial = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) initial.getRequest().getSession();
        write(session, post("/api/auth/login"), Map.of("username", username, "password", password))
                .andExpect(status().isOk());
        return session;
    }

    ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        var csrf = mapper.readTree(result.getResponse().getContentAsString());
        return mvc.perform(request.session(session)
                .header(csrf.get("headerName").asText(), csrf.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(body)));
    }

    ResultActions mutateWithCsrf(MockHttpSession session, MockHttpServletRequestBuilder request) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        var csrf = mapper.readTree(result.getResponse().getContentAsString());
        return mvc.perform(request.session(session)
                .header(csrf.get("headerName").asText(), csrf.get("token").asText()));
    }

    JsonNode intakeHousehold(String suffix, String usernameSuffix) throws Exception {
        String aptCode = prefix + suffix;
        jdbc.update("insert into apartments(code,floor,area,created_at,updated_at) values(?,3,80,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))", aptCode);
        Long apartmentId = jdbc.queryForObject("select id from apartments where code=?", Long.class, aptCode);
        LocalDate moveIn = LocalDate.now(VN_ZONE).minusDays(15);
        var result = write(admin, post("/api/households"), Map.of(
                "apartmentId", apartmentId,
                "moveInDate", moveIn.toString(),
                "representative", Map.of(
                        "fullName", "Chủ hộ " + suffix,
                        "birthDate", "1986-05-12",
                        "gender", "MALE",
                        "phone", "0900111222",
                        "identityNumber", nextIdentity()),
                "account", Map.of("username", prefix + usernameSuffix, "password", "secret123", "email", prefix + usernameSuffix + "@example.test"),
                "members", List.of(Map.of(
                        "fullName", "Thành viên " + suffix,
                        "birthDate", "1992-09-20",
                        "gender", "FEMALE",
                        "relationship", "Vợ",
                        "identityNumber", nextIdentity()))))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsByteArray());
    }

    @Test
    void invoiceReceiptValidationsAndConcurrencyControl() throws Exception {
        var h = intakeHousehold("INV", "UINV");
        Long householdId = h.path("id").asLong();
        Long apartmentId = h.path("apartment").path("id").asLong();
        Long payerUserId = jdbc.queryForObject("select user_id from households where id=?", Long.class, householdId);

        Long invoiceId1 = createInvoiceForReceipt(apartmentId, householdId, payerUserId, prefix + "INV", "Chủ hộ INV", 960000L);
        List<ReceiptItemSnapshot> items = List.of(
                new ReceiptItemSnapshot("Phí dịch vụ", "m²", "80", 7000L, 560000L),
                new ReceiptItemSnapshot("Phí quản lý", "m²", "80", 5000L, 400000L));

        // Reject invalid payloads before writing
        assertThatThrownBy(() -> receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                invoiceId1, householdId, apartmentId, payerUserId, null, null,
                "Hóa đơn T12", items, 0L, PaymentMethod.CASH, staffId, "CASH_COUNTER", null, null)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                invoiceId1, householdId, apartmentId, payerUserId, null, null,
                "Hóa đơn T12", items, 960000L, PaymentMethod.CASH, null, "CASH_COUNTER", null, null)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                invoiceId1, householdId, apartmentId, payerUserId, null, null,
                "Hóa đơn T12", items, 960000L, PaymentMethod.QR, null, "VIETQR_MB", null, null)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                invoiceId1, householdId, apartmentId, payerUserId, null, null,
                "Hóa đơn T12", items, 960000L, PaymentMethod.CASH, staffId, "CASH_PENDING", null, null)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                invoiceId1, householdId, apartmentId, adminId, null, null,
                "Hóa đơn T12", items, 960000L, PaymentMethod.CASH, staffId, "CASH_COUNTER", null, null)))
                .isInstanceOf(BusinessException.class);

        Instant paidAtCash = Instant.parse("2026-12-01T03:00:00Z");
        ReceiptResponse cashReceipt = receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                invoiceId1,
                householdId,
                apartmentId,
                payerUserId,
                "Chủ hộ INV",
                prefix + "INV",
                "Thu phí chung cư tháng 12/2026",
                items,
                960000L,
                PaymentMethod.CASH,
                staffId,
                "CASH_COUNTER",
                paidAtCash,
                "Thu đủ tại quầy"));

        assertThat(cashReceipt.receiptCode()).matches("^PT-202612-[2-9A-HJ-NP-Z]{6}$");
        assertThat(cashReceipt.receiptType()).isEqualTo("INVOICE");
        assertThat(cashReceipt.paymentMethod()).isEqualTo("CASH");
        assertThat(cashReceipt.amount()).isEqualTo(960000L);
        assertThat(cashReceipt.confirmedById()).isEqualTo(staffId.toString());
        assertThat(cashReceipt.items()).hasSize(2);

        // Sequential duplicate invoice receipt -> 409 RECEIPT_ALREADY_EXISTS
        assertThatThrownBy(() -> receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                invoiceId1, householdId, apartmentId, payerUserId, null, null,
                "Thu lại", items, 960000L, PaymentMethod.CASH, staffId, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).code()).isEqualTo("RECEIPT_ALREADY_EXISTS"));

        // QR receipts cannot be created directly without verified bank transaction
        Long unverifiedQrInvId = createInvoiceForReceipt(apartmentId, householdId, payerUserId, prefix + "INV", "Chủ hộ INV", 960000L);
        assertThatThrownBy(() -> receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                unverifiedQrInvId, householdId, apartmentId, payerUserId, null, null,
                "Hóa đơn QR T12", items, 960000L, PaymentMethod.QR, null, "VIETQR_MB", Instant.parse("2026-12-02T17:30:00Z"), null)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).code()).isEqualTo("VALIDATION_ERROR"));

        // QR invoice receipt settles atomically via PaymentCompletionService without confirmedByUserId
        Long invoiceIdQr = unverifiedQrInvId;
        var qrCompleted = new TransactionTemplate(transactionManager).execute(status ->
                paymentCompletionService.complete(new CompleteInvoicePaymentCommand(
                        invoiceIdQr, BigDecimal.valueOf(960000L), PaymentMethod.QR,
                        "req-qr-" + prefix, "VIETQR_MB", "TXN-" + prefix + "-1",
                        "Chủ hộ INV", Instant.parse("2026-12-02T17:30:00Z"), null), null));
        ReceiptResponse qrReceipt = receiptService.detail(
                new com.bluemoon.security.SessionUser(adminId, "test_admin", "Admin", com.bluemoon.modules.user.entity.Role.ADMIN, 0L),
                qrCompleted.receiptId());
        assertThat(qrReceipt.confirmedById()).isNull();
        assertThat(qrReceipt.paymentChannel()).isEqualTo("VIETQR_MB");

        // Concurrent duplicate invoice receipts -> 1 created, 1 rejected with RECEIPT_ALREADY_EXISTS
        Long raceInvoiceId = createInvoiceForReceipt(apartmentId, householdId, payerUserId, prefix + "INV", "Chủ hộ INV", 500000L);
        var barrier = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Object> task = () -> {
                barrier.await();
                try {
                    return receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                            raceInvoiceId, householdId, apartmentId, payerUserId, null, null,
                            "Race invoice", items, 500000L, PaymentMethod.CASH, adminId, "CASH_COUNTER", null, null));
                } catch (BusinessException ex) {
                    return ex.code();
                }
            };
            Future<Object> f1 = pool.submit(task);
            Future<Object> f2 = pool.submit(task);
            List<Object> results = List.of(f1.get(), f2.get());
            assertThat(results).filteredOn(ReceiptResponse.class::isInstance).hasSize(1);
            assertThat(results).filteredOn("RECEIPT_ALREADY_EXISTS"::equals).hasSize(1);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("select count(*) from receipts where invoice_id=?", Integer.class, raceInvoiceId))
                .isEqualTo(1);
    }

    @Test
    void donationReceiptSupportsCashMultipleDonationsAndMovedOutFallback() throws Exception {
        var h = intakeHousehold("DON", "UDON");
        Long householdId = h.path("id").asLong();
        Long campaignId = createDonationCampaignForReceipt("DONC");

        // Voluntary donation supports both QR and CASH
        ReceiptResponse qrDonation = receiptService.createDonationReceipt(new CreateDonationReceiptCommand(
                campaignId, householdId, "Quỹ Vì người nghèo", List.of(), 200000L,
                PaymentMethod.QR, null, "VIETQR", null, "Ủng hộ qua QR"));
        assertThat(qrDonation.paymentMethod()).isEqualTo("QR");
        assertThat(qrDonation.paymentChannel()).isEqualTo("VIETQR");
        assertThat(qrDonation.confirmedById()).isNull();
        assertThat(qrDonation.payerUserId()).isNotNull();

        // Multiple CASH donations for same (household, campaign) are allowed and produce default item snapshot
        ReceiptResponse first = receiptService.createDonationReceipt(new CreateDonationReceiptCommand(
                campaignId, householdId, "Ủng hộ đồng bào lũ lụt", List.of(), 300000L,
                PaymentMethod.CASH, staffId, "CASH_COUNTER", null, "Đợt 1"));
        ReceiptResponse second = receiptService.createDonationReceipt(new CreateDonationReceiptCommand(
                campaignId, householdId, "Ủng hộ đồng bào lũ lụt", List.of(), 200000L,
                PaymentMethod.CASH, adminId, "CASH_COUNTER", null, "Đóng góp bổ sung"));

        assertThat(first.receiptCode()).isNotEqualTo(second.receiptCode());
        assertThat(first.payerUserId()).isNotNull();
        assertThat(first.items()).hasSize(1);
        assertThat(first.items().get(0).amount()).isEqualTo(300000L);

        // Move household out -> subsequent donation receipt leaves payerUserId null cleanly
        write(admin, post("/api/households/" + householdId + "/move-out"), Map.of(
                "moveOutDate", LocalDate.now(VN_ZONE).toString(),
                "reason", "Chuyển đi"))
                .andExpect(status().isOk());

        ReceiptResponse afterMoveOut = receiptService.createDonationReceipt(new CreateDonationReceiptCommand(
                campaignId, householdId, "Quyết toán ủng hộ cuối kỳ", List.of(), 100000L,
                PaymentMethod.CASH, adminId, null, null, null));
        assertThat(afterMoveOut.payerUserId()).isNull();
        assertThat(afterMoveOut.payerName()).isNotBlank();
    }

    @Test
    void filteringPaginationImmutabilityAndResidentIsolationT27() throws Exception {
        var h1 = intakeHousehold("ISO1", "UISO1");
        var h2 = intakeHousehold("ISO2", "UISO2");
        Long h1Id = h1.path("id").asLong();
        Long h1AptId = h1.path("apartment").path("id").asLong();
        Long h1UserId = jdbc.queryForObject("select user_id from households where id=?", Long.class, h1Id);
        Long h1MemberId = nonHeadMemberId(h1);

        Long h2Id = h2.path("id").asLong();
        Long h2AptId = h2.path("apartment").path("id").asLong();
        Long h2UserId = jdbc.queryForObject("select user_id from households where id=?", Long.class, h2Id);

        Long campaignId = createDonationCampaignForReceipt("ISOC");
        Long h1CashInvId = createInvoiceForReceipt(h1AptId, h1Id, h1UserId, prefix + "ISO1", "Chủ hộ ISO1", 400000L);
        ReceiptResponse r1 = receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                h1CashInvId, h1Id, h1AptId, h1UserId, null, null,
                "Phí căn hộ H1 tháng 12",
                List.of(new ReceiptItemSnapshot("Phí dịch vụ", "m²", "80", 5000L, 400000L)),
                400000L, PaymentMethod.CASH, staffId, "CASH_COUNTER",
                Instant.parse("2026-12-01T02:00:00Z"), "Tiền mặt H1"));

        Long h1QrInvId = createInvoiceForReceipt(h1AptId, h1Id, h1UserId, prefix + "ISO1", "Chủ hộ ISO1", 480000L);
        var r2Completed = new TransactionTemplate(transactionManager).execute(status ->
                paymentCompletionService.complete(new CompleteInvoicePaymentCommand(
                        h1QrInvId, BigDecimal.valueOf(480000L), PaymentMethod.QR,
                        "req-iso-qr-" + prefix, "VIETQR_BANK", "TXN-" + prefix + "-2",
                        "Chủ hộ ISO1", Instant.parse("2026-12-02T17:30:00Z"), "VN 00:30 ngày 03/12"), null));
        ReceiptResponse r2 = receiptService.detail(
                new com.bluemoon.security.SessionUser(adminId, "test_admin", "Admin", com.bluemoon.modules.user.entity.Role.ADMIN, 0L),
                r2Completed.receiptId());

        ReceiptResponse r3 = receiptService.createDonationReceipt(new CreateDonationReceiptCommand(
                campaignId, h2Id, "Quỹ khuyến học chung cư", List.of(), 250000L,
                PaymentMethod.CASH, adminId, "CASH_COUNTER",
                Instant.parse("2026-12-03T04:00:00Z"), "H2 đóng góp"));

        // Admin/Staff filters (including VN timezone midnight boundary 2026-12-02T17:30Z -> 2026-12-03 VN)
        mvc.perform(get("/api/receipts").session(admin)
                .param("fromDate", "2026-12-03")
                .param("toDate", "2026-12-03")
                .param("q", prefix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mvc.perform(get("/api/receipts").session(staff)
                .param("receiptType", "DONATION")
                .param("paymentMethod", "CASH")
                .param("donationCampaignId", campaignId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(r3.id()));

        mvc.perform(get("/api/receipts").session(admin)
                .param("fromDate", "2026-12-05")
                .param("toDate", "2026-12-01"))
                .andExpect(status().isBadRequest());

        // Strict immutability: HTTP POST/PUT/PATCH/DELETE on /api/receipts are unsupported (405 Method Not Allowed)
        mutateWithCsrf(admin, post("/api/receipts")).andExpect(status().isMethodNotAllowed());
        mutateWithCsrf(admin, put("/api/receipts/" + r1.id())).andExpect(status().isMethodNotAllowed());
        mutateWithCsrf(admin, patch("/api/receipts/" + r1.id())).andExpect(status().isMethodNotAllowed());
        mutateWithCsrf(admin, delete("/api/receipts/" + r1.id())).andExpect(status().isMethodNotAllowed());

        // T27 before head transfer: u1 sees only own 2 receipts, gets 403 on h2
        var u1Session = login(prefix + "UISO1", "secret123");
        mvc.perform(get("/api/receipts/me").session(u1Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/receipts/" + r1.id()).session(u1Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptCode").value(r1.receiptCode()));
        mvc.perform(get("/api/receipts/" + r3.id()).session(u1Session))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/receipts").session(u1Session).param("householdId", h2Id.toString()))
                .andExpect(status().isForbidden());

        // Transfer H1 representative to member -> new head (u1_new) must NOT read previous head's receipts!
        String newHeadUsername = prefix + "U1NEW";
        write(admin, put("/api/households/" + h1Id + "/representative"), Map.of(
                "residentId", h1MemberId,
                "previousHeadMoveOut", false,
                "previousHeadRelationship", "Chồng",
                "effectiveDate", LocalDate.now(VN_ZONE).toString(),
                "reason", "Đổi chủ hộ bàn giao nghĩa vụ",
                "account", Map.of("username", newHeadUsername, "password", "newpass123", "email", prefix + "newhead@example.test")))
                .andExpect(status().isOk());

        var newHeadSession = login(newHeadUsername, "newpass123");
        mvc.perform(get("/api/receipts").session(newHeadSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/receipts/me").session(newHeadSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/receipts/" + r1.id()).session(newHeadSession))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/receipts/" + r2.id()).session(newHeadSession))
                .andExpect(status().isForbidden());

        // Admin/Staff can still read old head's immutable historical receipt with preserved snapshot
        mvc.perform(get("/api/receipts/" + r1.id()).session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payerUserId").value(h1UserId.toString()))
                .andExpect(jsonPath("$.payerName").value("Chủ hộ ISO1"));

        // Also move out H2 and move in new household at SAME apartment -> new resident sees 0 and 403 on r3
        write(admin, post("/api/households/" + h2Id + "/move-out"), Map.of(
                "moveOutDate", LocalDate.now(VN_ZONE).toString(),
                "reason", "H2 chuyển đi"))
                .andExpect(status().isOk());
        write(admin, post("/api/households"), Map.of(
                "apartmentId", h2AptId,
                "moveInDate", LocalDate.now(VN_ZONE).toString(),
                "representative", Map.of(
                        "fullName", "Chủ hộ mới H2",
                        "birthDate", "1990-01-01",
                        "gender", "MALE",
                        "phone", "0900333444",
                        "identityNumber", nextIdentity()),
                "account", Map.of("username", prefix + "H2NEXT", "password", "secret123", "email", prefix + "next@example.test"),
                "members", List.of()))
                .andExpect(status().isCreated());
        var h2NextSession = login(prefix + "H2NEXT", "secret123");
        mvc.perform(get("/api/receipts/me").session(h2NextSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/receipts/" + r3.id()).session(h2NextSession))
                .andExpect(status().isForbidden());
        assertThat(h2UserId).isNotNull();
    }

    private Long nonHeadMemberId(JsonNode household) {
        for (JsonNode member : household.path("members")) {
            if (!member.path("representative").asBoolean()) {
                return member.path("id").asLong();
            }
        }
        throw new IllegalStateException("Expected non-head member");
    }
}
