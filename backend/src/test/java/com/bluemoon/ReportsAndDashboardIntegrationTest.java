package com.bluemoon;

import com.bluemoon.modules.receipt.dto.CreateDonationReceiptCommand;
import com.bluemoon.modules.receipt.dto.CreateInvoiceReceiptCommand;
import com.bluemoon.modules.receipt.dto.ReceiptItemSnapshot;
import com.bluemoon.modules.receipt.dto.ReceiptResponse;
import com.bluemoon.modules.receipt.entity.PaymentMethod;
import com.bluemoon.modules.receipt.service.ReceiptService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class ReportsAndDashboardIntegrationTest {
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final AtomicLong IDENTITY_SEQ =
            new AtomicLong((System.currentTimeMillis() % 7_000_000_000L) + 3_000_000_000L);
    private static final AtomicInteger PERIOD_OFFSET = new AtomicInteger(300);

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired ReceiptService receiptService;

    String prefix;
    MockHttpSession admin;
    MockHttpSession staff;
    Long adminId;
    Long staffId;
    Long serviceFeeTypeId;
    Long managementFeeTypeId;

    @BeforeEach
    void setup() throws Exception {
        prefix = "P15" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        admin = login("test_admin", "Admin-Test-Only-2026");
        staff = login("test_staff", "Staff-Test-Only-2026");
        adminId = jdbc.queryForObject("select id from users where username='test_admin'", Long.class);
        staffId = jdbc.queryForObject("select id from users where username='test_staff'", Long.class);
        List<Long> existingService = jdbc.queryForList("select id from fee_types where code='SERVICE'", Long.class);
        if (existingService.isEmpty()) {
            jdbc.update("insert into fee_types(code,name) values('SERVICE', ?)", prefix + " Service");
            serviceFeeTypeId = jdbc.queryForObject("select id from fee_types where name=?", Long.class, prefix + " Service");
        } else {
            serviceFeeTypeId = existingService.get(0);
        }
        List<Long> existingMgmt = jdbc.queryForList("select id from fee_types where code='MANAGEMENT'", Long.class);
        if (existingMgmt.isEmpty()) {
            jdbc.update("insert into fee_types(code,name) values('MANAGEMENT', ?)", prefix + " Management");
            managementFeeTypeId = jdbc.queryForObject("select id from fee_types where name=?", Long.class, prefix + " Management");
        } else {
            managementFeeTypeId = existingMgmt.get(0);
        }
    }

    @AfterEach
    void cleanup() {
        jdbc.update("delete e from payment_events e join payment_transactions t on t.id=e.payment_transaction_id join invoices i on i.id=t.invoice_id join apartments a on a.id=i.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete from payment_events where event_id like ?", prefix + "%");
        jdbc.update("delete t from payment_transactions t join invoices i on i.id=t.invoice_id join apartments a on a.id=i.apartment_id where a.code like ?", prefix + "%");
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

    @Test
    void feeStatisticsAndCashFlowSeparatePeriodDebtFromPaidAtAndExcludeExceptions() throws Exception {
        var h1 = intakeHousehold("FEE1", "UFEE1");
        var h2 = intakeHousehold("FEE2", "UFEE2");
        Long h1Id = h1.path("id").asLong();
        Long h1AptId = h1.path("apartment").path("id").asLong();
        Long h1UserId = jdbc.queryForObject("select user_id from households where id=?", Long.class, h1Id);
        Long h2Id = h2.path("id").asLong();
        Long h2AptId = h2.path("apartment").path("id").asLong();
        Long h2UserId = jdbc.queryForObject("select user_id from households where id=?", Long.class, h2Id);

        int year = 2085;
        int month = 1;
        // Pick an unused period year if concurrency/offset stepped past
        int offset = PERIOD_OFFSET.incrementAndGet();
        year = 2085 + offset;
        String periodName = prefix + " Ky T01";
        jdbc.update(
                "insert into fee_periods(year,month,name,created_by,due_date,expected_end_date) values(?,?,?,?,?,?)",
                year, month, periodName, adminId, LocalDate.of(year, month, 20), LocalDate.of(year, month, 28));
        Long feePeriodId = jdbc.queryForObject("select id from fee_periods where name=?", Long.class, periodName);

        Long inv1 = createInvoiceWithItems(feePeriodId, h1AptId, h1Id, h1UserId, prefix + "FEE1", "Chủ hộ FEE1", 1_000_000L);
        Long inv2 = createInvoiceWithItems(feePeriodId, h2AptId, h2Id, h2UserId, prefix + "FEE2", "Chủ hộ FEE2", 1_000_000L);

        // Pay invoice 1 in February (2085/year + month 2): 20xx-02-03 12:00 VN = 05:00Z
        Instant febPaidAt = LocalDate.of(year, 2, 3).atTime(12, 0).atZone(VN_ZONE).toInstant();
        receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                inv1, h1Id, h1AptId, h1UserId, "Chủ hộ FEE1", prefix + "FEE1",
                "Phí tháng 01/" + year,
                List.of(new ReceiptItemSnapshot("Phí dịch vụ", "m²", "80", 12500L, 1_000_000L)),
                1_000_000L, PaymentMethod.CASH, staffId, "CASH_COUNTER", febPaidAt, "Nộp tháng 2"));
        jdbc.update("update invoices set status='PAID' where id=?", inv1);

        // Create reconciliation exceptions + pending TX on inv2: MUST NOT be counted into paid or cash-flow!
        jdbc.update(
                "insert into payment_transactions(invoice_id,payment_channel,request_id,provider_reference,expected_amount,received_amount,currency,status,expires_at) "
                        + "values(?,'VIETQR_MOCK',?,?,1000000,500000,'VND','MISMATCH',UTC_TIMESTAMP(6))",
                inv2, prefix + "-REQ-1", prefix + "-REF-1");
        Long mismatchTxId = jdbc.queryForObject(
                "select id from payment_transactions where provider_reference=?", Long.class, prefix + "-REF-1");
        jdbc.update(
                "insert into payment_events(payment_transaction_id,payment_channel,provider_reference,source_transaction_id,event_id,amount,currency,provider_status,signature_valid,disposition,payload) "
                        + "values(?,'VIETQR_MOCK',?, ?, ?, 500000,'VND','SUCCESS',TRUE,'MISMATCH','{}')",
                mismatchTxId, prefix + "-REF-1", prefix + "-SRC-1", prefix + "-EVT-1");
        jdbc.update(
                "insert into payment_events(payment_transaction_id,payment_channel,provider_reference,source_transaction_id,event_id,amount,currency,provider_status,signature_valid,disposition,payload) "
                        + "values(?,'VIETQR_MOCK',?, ?, ?, 1000000,'VND','SUCCESS',TRUE,'DUPLICATE','{}')",
                mismatchTxId, prefix + "-REF-1", prefix + "-SRC-2", prefix + "-EVT-2");

        // Period debt report: 2,000,000 total (no JOIN inflation from 2 invoice_items or payment_transactions), 1,000,000 paid, 1,000,000 unpaid
        mvc.perform(get("/api/invoice-statistics").session(staff).param("feePeriodId", feePeriodId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.totalAmount").value("2000000"))
                .andExpect(jsonPath("$.totals.paidAmount").value("1000000"))
                .andExpect(jsonPath("$.totals.unpaidAmount").value("1000000"))
                .andExpect(jsonPath("$.totals.invoiceCount").value(2))
                .andExpect(jsonPath("$.totals.paidCount").value(1))
                .andExpect(jsonPath("$.totals.unpaidCount").value(1))
                .andExpect(jsonPath("$.totals.collectionRate").value("50.00"));

        // January cash-flow is 0 because H1 paid in February
        mvc.perform(get("/api/invoice-statistics/cash-flow").session(admin)
                .param("fromDate", year + "-01-01")
                .param("toDate", year + "-01-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCollected").value("0"))
                .andExpect(jsonPath("$.receiptCount").value(0));

        // February cash-flow reflects 1,000,000 CASH on 20xx-02-03, plus >=2 openExceptionCount outside revenue
        mvc.perform(get("/api/invoice-statistics/cash-flow").session(staff)
                .param("fromDate", year + "-02-01")
                .param("toDate", year + "-02-28"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCollected").value("1000000"))
                .andExpect(jsonPath("$.cashAmount").value("1000000"))
                .andExpect(jsonPath("$.qrAmount").value("0"))
                .andExpect(jsonPath("$.receiptCount").value(1))
                .andExpect(jsonPath("$.cashCount").value(1))
                .andExpect(jsonPath("$.dailyBreakdown[0].date").value(year + "-02-03"))
                .andExpect(jsonPath("$.dailyBreakdown[0].totalAmount").value("1000000"));

        // Invalid range -> 400
        mvc.perform(get("/api/invoice-statistics/cash-flow").session(admin)
                .param("fromDate", year + "-02-10")
                .param("toDate", year + "-02-01"))
                .andExpect(status().isBadRequest());

        // RESIDENT forbidden on management statistics & cash-flow
        var r1 = login(prefix + "UFEE1", "secret123");
        mvc.perform(get("/api/invoice-statistics").session(r1)).andExpect(status().isForbidden());
        mvc.perform(get("/api/invoice-statistics/cash-flow").session(r1)).andExpect(status().isForbidden());
    }

    @Test
    void donationReportCountsDistinctHouseholdsAndFiltersByDateAndStatus() throws Exception {
        var h1 = intakeHousehold("DN1", "UDN1");
        var h2 = intakeHousehold("DN2", "UDN2");
        Long h1Id = h1.path("id").asLong();
        Long h2Id = h2.path("id").asLong();

        String openCode = (prefix + "OPEN").substring(0, Math.min(32, (prefix + "OPEN").length()));
        String closedCode = (prefix + "CLSD").substring(0, Math.min(32, (prefix + "CLSD").length()));
        jdbc.update(
                "insert into donation_campaigns(code,name,purpose,starts_on,ends_on,status,created_by) values(?,?,?,'2086-03-01','2086-03-31','OPEN',?)",
                openCode, prefix + " Quỹ khuyến học", "Hỗ trợ học sinh", adminId);
        jdbc.update(
                "insert into donation_campaigns(code,name,purpose,starts_on,ends_on,status,created_by) values(?,?,?,'2086-02-01','2086-02-28','CLOSED',?)",
                closedCode, prefix + " Quỹ cứu trợ cũ", "Đã kết thúc", adminId);
        Long openId = jdbc.queryForObject("select id from donation_campaigns where code=?", Long.class, openCode);
        Long closedId = jdbc.queryForObject("select id from donation_campaigns where code=?", Long.class, closedCode);

        Instant mar10 = LocalDate.of(2086, 3, 10).atTime(9, 0).atZone(VN_ZONE).toInstant();
        Instant mar15 = LocalDate.of(2086, 3, 15).atTime(14, 0).atZone(VN_ZONE).toInstant();
        Instant feb20 = LocalDate.of(2086, 2, 20).atTime(10, 0).atZone(VN_ZONE).toInstant();

        // H1 donates TWICE + H2 donates ONCE in March 2086 -> distinct households = 2, count = 3, sum = 850,000
        receiptService.createDonationReceipt(new CreateDonationReceiptCommand(
                openId, h1Id, "Quỹ khuyến học", List.of(), 100_000L, PaymentMethod.CASH, staffId, "CASH_COUNTER", mar10, "Lần 1"));
        receiptService.createDonationReceipt(new CreateDonationReceiptCommand(
                openId, h1Id, "Quỹ khuyến học", List.of(), 250_000L, PaymentMethod.CASH, staffId, "CASH_COUNTER", mar10.plusSeconds(3600), "Lần 2"));
        receiptService.createDonationReceipt(new CreateDonationReceiptCommand(
                openId, h2Id, "Quỹ khuyến học", List.of(), 500_000L, PaymentMethod.CASH, adminId, "CASH_COUNTER", mar15, "H2 đóng"));
        receiptService.createDonationReceipt(new CreateDonationReceiptCommand(
                closedId, h1Id, "Quỹ cứu trợ cũ", List.of(), 200_000L, PaymentMethod.CASH, adminId, "CASH_COUNTER", feb20, "Tháng 2"));

        var marchResult = mvc.perform(get("/api/reports/donations").session(staff)
                .param("fromDate", "2086-03-01")
                .param("toDate", "2086-03-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value("850000"))
                .andExpect(jsonPath("$.distinctHouseholdCount").value(2))
                .andExpect(jsonPath("$.donationCount").value(3))
                .andReturn();
        JsonNode marchJson = mapper.readTree(marchResult.getResponse().getContentAsByteArray());
        JsonNode openRow = findById(marchJson.path("campaigns"), openId.toString());
        assertThat(openRow.path("totalAmount").asText()).isEqualTo("850000");
        assertThat(openRow.path("distinctHouseholdCount").asLong()).isEqualTo(2L);
        assertThat(openRow.path("donationCount").asLong()).isEqualTo(3L);

        // Status filter CLOSED excludes openId
        var closedResult = mvc.perform(get("/api/reports/donations").session(admin).param("status", "CLOSED"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode closedJson = mapper.readTree(closedResult.getResponse().getContentAsByteArray());
        assertThat(findByIdOrNull(closedJson.path("campaigns"), openId.toString())).isNull();
        assertThat(findById(closedJson.path("campaigns"), closedId.toString()).path("totalAmount").asText()).isEqualTo("200000");

        var residentSession = login(prefix + "UDN1", "secret123");
        mvc.perform(get("/api/reports/donations").session(residentSession)).andExpect(status().isForbidden());
    }

    @Test
    void residencyReportCountsOccupancyActiveRegistrationsAndEvents() throws Exception {
        JsonNode baseline = mapper.readTree(mvc.perform(get("/api/reports/residency").session(admin)
                .param("asOfDate", "2087-05-15")
                .param("fromDate", "2087-05-01")
                .param("toDate", "2087-05-31"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());

        // 1 vacant apartment + 1 occupied apartment (2 active residents)
        jdbc.update("insert into apartments(code,floor,area,created_at,updated_at) values(?,4,65,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))", prefix + "VAC");
        var occupied = intakeHousehold("OCC", "UOCC");
        Long householdId = occupied.path("id").asLong();
        Long headResidentId = headResidentId(occupied);
        Long memberResidentId = nonHeadMemberId(occupied);

        // Active temporary absence on 2087-05-15 -> counted (+1)
        jdbc.update(
                "insert into residence_registrations(resident_id,household_id,registration_type,status,start_date,end_date,address_or_destination,reason,registered_by) "
                        + "values(?,?,'TEMPORARY_ABSENCE','ACTIVE','2087-05-01','2087-05-30','Hà Nội',?,'1')",
                memberResidentId, householdId, prefix + " Công tác");
        // Expired temporary residence as of 2087-05-15 (ended 2087-05-10) -> NOT counted (+0)
        jdbc.update(
                "insert into residence_registrations(resident_id,household_id,registration_type,status,start_date,end_date,address_or_destination,reason,registered_by) "
                        + "values(?,?,'TEMPORARY_RESIDENCE','ACTIVE','2087-04-01','2087-05-10','BlueMoon',?,'1')",
                headResidentId, householdId, prefix + " Hết hạn");
        // Historical MOVE_IN event inside [2087-05-01, 2087-05-31]
        jdbc.update(
                "insert into residence_events(resident_id,household_id,apartment_id,event_type,effective_date,reason,recorded_by,recorded_at) "
                        + "values(?,?,?, 'MOVE_IN', '2087-05-10', ?, ?, UTC_TIMESTAMP(6))",
                headResidentId, householdId, occupied.path("apartment").path("id").asLong(), prefix + " Chuyển vào test", adminId);

        JsonNode after = mapper.readTree(mvc.perform(get("/api/reports/residency").session(staff)
                .param("asOfDate", "2087-05-15")
                .param("fromDate", "2087-05-01")
                .param("toDate", "2087-05-31"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());

        assertThat(after.path("apartments").path("total").asLong())
                .isEqualTo(baseline.path("apartments").path("total").asLong() + 2L);
        assertThat(after.path("apartments").path("occupied").asLong())
                .isEqualTo(baseline.path("apartments").path("occupied").asLong() + 1L);
        assertThat(after.path("apartments").path("vacant").asLong())
                .isEqualTo(baseline.path("apartments").path("vacant").asLong() + 1L);
        assertThat(after.path("residingHouseholds").asLong())
                .isEqualTo(baseline.path("residingHouseholds").asLong() + 1L);
        assertThat(after.path("activeResidents").asLong())
                .isEqualTo(baseline.path("activeResidents").asLong() + 2L);
        assertThat(after.path("registrations").path("permanentResidence").asLong())
                .isEqualTo(baseline.path("registrations").path("permanentResidence").asLong() + 2L);
        assertThat(after.path("registrations").path("temporaryAbsence").asLong())
                .isEqualTo(baseline.path("registrations").path("temporaryAbsence").asLong() + 1L);
        assertThat(after.path("registrations").path("temporaryResidence").asLong())
                .isEqualTo(baseline.path("registrations").path("temporaryResidence").asLong());
        assertThat(after.path("events").path("moveIn").asLong())
                .isEqualTo(baseline.path("events").path("moveIn").asLong() + 1L);

        // Register a new temporary-residence guest on 2087-05-15 -> increments activeResidents & temporaryResidence ONLY, NOT permanentResidence
        write(admin, post("/api/residence-registrations"), Map.of(
                "householdId", householdId,
                "registrationType", "TEMPORARY_RESIDENCE",
                "startDate", "2087-05-01",
                "endDate", "2087-06-30",
                "addressOrDestination", "Khách tạm trú test",
                "reason", "Đăng ký tạm trú mới",
                "newResident", Map.of(
                        "fullName", "Khách Tạm Trú",
                        "birthDate", "1995-07-12",
                        "gender", "FEMALE",
                        "relationship", "Khác",
                        "identityNumber", nextIdentity())))
                .andExpect(status().isCreated());

        JsonNode withGuest = mapper.readTree(mvc.perform(get("/api/reports/residency").session(staff)
                .param("asOfDate", "2087-05-15")
                .param("fromDate", "2087-05-01")
                .param("toDate", "2087-05-31"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        assertThat(withGuest.path("activeResidents").asLong())
                .isEqualTo(baseline.path("activeResidents").asLong() + 3L);
        assertThat(withGuest.path("registrations").path("permanentResidence").asLong())
                .isEqualTo(baseline.path("registrations").path("permanentResidence").asLong() + 2L);
        assertThat(withGuest.path("registrations").path("temporaryResidence").asLong())
                .isEqualTo(baseline.path("registrations").path("temporaryResidence").asLong() + 1L);

        var residentSession = login(prefix + "UOCC", "secret123");
        mvc.perform(get("/api/reports/residency").session(residentSession)).andExpect(status().isForbidden());
    }

    @Test
    void dashboardRoleIsolationProtectsResidentAndPriorHead() throws Exception {
        var h1 = intakeHousehold("DB1", "UDB1");
        var h2 = intakeHousehold("DB2", "UDB2");
        Long h1Id = h1.path("id").asLong();
        Long h1AptId = h1.path("apartment").path("id").asLong();
        Long h1UserId = jdbc.queryForObject("select user_id from households where id=?", Long.class, h1Id);
        Long h1MemberId = nonHeadMemberId(h1);

        Long h2Id = h2.path("id").asLong();
        Long h2AptId = h2.path("apartment").path("id").asLong();
        Long h2UserId = jdbc.queryForObject("select user_id from households where id=?", Long.class, h2Id);

        int offset1 = PERIOD_OFFSET.incrementAndGet();
        int y1 = 2088 + offset1;
        jdbc.update(
                "insert into fee_periods(year,month,name,created_by,due_date,expected_end_date) values(?,1,?,?,?,?)",
                y1, prefix + " OverduePeriod", adminId, LocalDate.now(VN_ZONE).minusDays(3), LocalDate.now(VN_ZONE).plusDays(5));
        Long overduePeriodId = jdbc.queryForObject("select id from fee_periods where name=?", Long.class, prefix + " OverduePeriod");

        int offset2 = PERIOD_OFFSET.incrementAndGet();
        int y2 = 2088 + offset2;
        jdbc.update(
                "insert into fee_periods(year,month,name,created_by,due_date,expected_end_date) values(?,1,?,?,?,?)",
                y2, prefix + " PaidPeriod", adminId, LocalDate.now(VN_ZONE).plusDays(10), LocalDate.now(VN_ZONE).plusDays(20));
        Long paidPeriodId = jdbc.queryForObject("select id from fee_periods where name=?", Long.class, prefix + " PaidPeriod");

        // Unpaid overdue invoice for u1 (500,000), Paid invoice for u1 (400,000), Paid invoice for u2 (900,000)
        createInvoiceWithItems(overduePeriodId, h1AptId, h1Id, h1UserId, prefix + "DB1", "Chủ hộ DB1", 500_000L);
        Long u1PaidInv = createInvoiceWithItems(paidPeriodId, h1AptId, h1Id, h1UserId, prefix + "DB1", "Chủ hộ DB1", 400_000L);
        Long u2PaidInv = createInvoiceWithItems(paidPeriodId, h2AptId, h2Id, h2UserId, prefix + "DB2", "Chủ hộ DB2", 900_000L);
        ReceiptResponse rU1 = receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                u1PaidInv, h1Id, h1AptId, h1UserId, "Chủ hộ DB1", prefix + "DB1",
                prefix + " Receipt U1",
                List.of(new ReceiptItemSnapshot("Phí", "m²", "80", 5000L, 400_000L)),
                400_000L, PaymentMethod.CASH, staffId, "CASH_COUNTER", Instant.now(), null));
        jdbc.update("update invoices set status='PAID' where id=?", u1PaidInv);
        ReceiptResponse rU2 = receiptService.createInvoiceReceipt(new CreateInvoiceReceiptCommand(
                u2PaidInv, h2Id, h2AptId, h2UserId, "Chủ hộ DB2", prefix + "DB2",
                prefix + " Receipt U2",
                List.of(new ReceiptItemSnapshot("Phí", "m²", "80", 11250L, 900_000L)),
                900_000L, PaymentMethod.CASH, staffId, "CASH_COUNTER", Instant.now(), null));
        jdbc.update("update invoices set status='PAID' where id=?", u2PaidInv);

        // Pending residence request created by u1
        jdbc.update(
                "insert into residence_requests(household_id,resident_id,request_type,request_data,before_snapshot,reason,status,requested_by) "
                        + "values(?,?,'UPDATE_RESIDENT','{\"phone\":\"0909888777\"}','{\"phone\":\"0900111222\"}',?,'PENDING',?)",
                h1Id, h1MemberId, prefix + " Request", h1UserId);

        // Management dashboard for ADMIN and STAFF
        mvc.perform(get("/api/dashboard").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("MANAGEMENT"))
                .andExpect(jsonPath("$.management").isMap())
                .andExpect(jsonPath("$.resident").doesNotExist());
        mvc.perform(get("/api/dashboard").session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("MANAGEMENT"))
                .andExpect(jsonPath("$.management.pendingRequests").isNumber());

        // Resident dashboard for u1 sees ONLY own household, 1 unpaid/overdue (500,000), 1 pending request, and rU1 receipt
        var u1Session = login(prefix + "UDB1", "secret123");
        var u1Dash = mvc.perform(get("/api/dashboard").session(u1Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("RESIDENT"))
                .andExpect(jsonPath("$.management").doesNotExist())
                .andExpect(jsonPath("$.resident.hasActiveHousehold").value(true))
                .andExpect(jsonPath("$.resident.apartmentCode").value(prefix + "DB1"))
                .andExpect(jsonPath("$.resident.activeMemberCount").value(2))
                .andExpect(jsonPath("$.resident.pendingRequestCount").value(1))
                .andExpect(jsonPath("$.resident.unpaidInvoiceCount").value(1))
                .andExpect(jsonPath("$.resident.unpaidInvoiceAmount").value("500000"))
                .andExpect(jsonPath("$.resident.overdueInvoiceCount").value(1))
                .andExpect(jsonPath("$.resident.recentReceipts.length()").value(1))
                .andExpect(jsonPath("$.resident.recentReceipts[0].receiptCode").value(rU1.receiptCode()))
                .andReturn();
        assertThat(u1Dash.getResponse().getContentAsString()).doesNotContain(rU2.receiptCode());

        // u2 sees only own rU2 and zero unpaid invoices
        var u2Session = login(prefix + "UDB2", "secret123");
        mvc.perform(get("/api/dashboard").session(u2Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resident.unpaidInvoiceCount").value(0))
                .andExpect(jsonPath("$.resident.recentReceipts[0].receiptCode").value(rU2.receiptCode()));

        // Transfer head of H1 to member -> new head MUST NOT see old head's invoices, requests, or rU1
        String newHeadUsername = prefix + "DB1NEW";
        write(admin, put("/api/households/" + h1Id + "/representative"), Map.of(
                "residentId", h1MemberId,
                "previousHeadMoveOut", false,
                "previousHeadRelationship", "Chồng",
                "effectiveDate", LocalDate.now(VN_ZONE).toString(),
                "reason", "Đổi chủ hộ",
                "account", Map.of("username", newHeadUsername, "password", "newpass123", "email", prefix + "dbnew@example.test")))
                .andExpect(status().isOk());

        var newHeadSession = login(newHeadUsername, "newpass123");
        mvc.perform(get("/api/dashboard").session(newHeadSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resident.hasActiveHousehold").value(true))
                .andExpect(jsonPath("$.resident.apartmentCode").value(prefix + "DB1"))
                .andExpect(jsonPath("$.resident.unpaidInvoiceCount").value(0))
                .andExpect(jsonPath("$.resident.pendingRequestCount").value(0))
                .andExpect(jsonPath("$.resident.recentReceipts.length()").value(0));
    }

    private Long createInvoiceWithItems(
            Long feePeriodId, Long apartmentId, Long householdId, Long responsibleUserId, String aptCode, String payerName, long totalAmount) {
        int offset = PERIOD_OFFSET.incrementAndGet();
        String invoiceNo = "INV-" + prefix + "-" + offset;
        jdbc.update(
                "insert into invoices(invoice_no,apartment_id,household_id,fee_period_id,responsible_user_id,apartment_code_snapshot,apartment_area_snapshot,payer_name_snapshot,total_amount,issued_by,issued_at) values(?,?,?,?,?,?,80.00,?,?,?,UTC_TIMESTAMP(6))",
                invoiceNo, apartmentId, householdId, feePeriodId, responsibleUserId, aptCode, payerName, totalAmount, adminId);
        Long invoiceId = jdbc.queryForObject("select id from invoices where invoice_no=?", Long.class, invoiceNo);
        long half = totalAmount / 2L;
        jdbc.update(
                "insert into invoice_items(invoice_id,fee_type_id,fee_name_snapshot,unit_snapshot,area_snapshot,unit_price_snapshot,amount) values(?,?,'Phí dịch vụ','VND/M2/MONTH',80.00,?,?)",
                invoiceId, serviceFeeTypeId, BigDecimal.valueOf(half / 80L), BigDecimal.valueOf(half));
        jdbc.update(
                "insert into invoice_items(invoice_id,fee_type_id,fee_name_snapshot,unit_snapshot,area_snapshot,unit_price_snapshot,amount) values(?,?,'Phí quản lý','VND/M2/MONTH',80.00,?,?)",
                invoiceId, managementFeeTypeId, BigDecimal.valueOf((totalAmount - half) / 80L), BigDecimal.valueOf(totalAmount - half));
        return invoiceId;
    }

    private String nextIdentity() {
        return String.format("09%010d", IDENTITY_SEQ.incrementAndGet() % 10_000_000_000L);
    }

    private MockHttpSession login(String username, String password) throws Exception {
        var initial = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) initial.getRequest().getSession();
        write(session, post("/api/auth/login"), Map.of("username", username, "password", password))
                .andExpect(status().isOk());
        return session;
    }

    private ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        var csrf = mapper.readTree(result.getResponse().getContentAsString());
        return mvc.perform(request.session(session)
                .header(csrf.get("headerName").asText(), csrf.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(body)));
    }

    private JsonNode intakeHousehold(String suffix, String usernameSuffix) throws Exception {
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

    private Long headResidentId(JsonNode household) {
        for (JsonNode member : household.path("members")) {
            if (member.path("representative").asBoolean()) {
                return member.path("id").asLong();
            }
        }
        throw new IllegalStateException("Expected representative");
    }

    private Long nonHeadMemberId(JsonNode household) {
        for (JsonNode member : household.path("members")) {
            if (!member.path("representative").asBoolean()) {
                return member.path("id").asLong();
            }
        }
        throw new IllegalStateException("Expected non-head member");
    }

    private JsonNode findById(JsonNode array, String id) {
        JsonNode found = findByIdOrNull(array, id);
        if (found == null) {
            throw new AssertionError("Missing id " + id + " in " + array);
        }
        return found;
    }

    private JsonNode findByIdOrNull(JsonNode array, String id) {
        for (JsonNode item : array) {
            if (id.equals(item.path("id").asText())) {
                return item;
            }
        }
        return null;
    }
}
