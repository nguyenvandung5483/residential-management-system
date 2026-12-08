package com.bluemoon;

import com.bluemoon.modules.receipt.dto.QrCallbackRequest;
import com.bluemoon.modules.receipt.service.PaymentSignature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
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
class EndToEndWorkflowIntegrationTest {
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final AtomicLong IDENTITY_SEQ =
            new AtomicLong((System.currentTimeMillis() % 7_000_000_000L) + 5_000_000_000L);
    private static final AtomicInteger PERIOD_OFFSET = new AtomicInteger(600);

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;

    String prefix;
    MockHttpSession admin;
    MockHttpSession staff;
    Long serviceFeeTypeId;
    Long managementFeeTypeId;

    @BeforeEach
    void setup() throws Exception {
        prefix = "E2E" + UUID.randomUUID().toString().replace("-", "").substring(0, 9);
        admin = login("test_admin", "Admin-Test-Only-2026");
        staff = login("test_staff", "Staff-Test-Only-2026");
        serviceFeeTypeId = ensureFeeType("SERVICE", "Phí dịch vụ E2E");
        managementFeeTypeId = ensureFeeType("MANAGEMENT", "Phí quản lý E2E");
    }

    @AfterEach
    void cleanup() {
        jdbc.update("delete e from payment_events e join payment_transactions t on t.id=e.payment_transaction_id join invoices i on i.id=t.invoice_id join apartments a on a.id=i.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete from payment_events where event_id like ?", prefix + "%");
        jdbc.update("delete t from payment_transactions t join invoices i on i.id=t.invoice_id join apartments a on a.id=i.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete r from receipts r join apartments a on a.id=r.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete from donation_campaigns where code like ?", prefix + "%");
        jdbc.update("delete n from payment_notifications n join invoices i on i.id=n.invoice_id join apartments a on a.id=i.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete sr from fee_period_start_results sr join fee_periods p on p.id=sr.fee_period_id where p.name like ?", prefix + "%");
        jdbc.update("delete pc from fee_period_payer_choices pc join fee_periods p on p.id=pc.fee_period_id where p.name like ?", prefix + "%");
        jdbc.update("delete ii from invoice_items ii join invoices i on i.id=ii.invoice_id join apartments a on a.id=i.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete i from invoices i join apartments a on a.id=i.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete pfi from period_fee_items pfi join fee_periods p on p.id=pfi.fee_period_id where p.name like ?", prefix + "%");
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
    void fullLifecycleFromApartmentIntakeThroughBillingPaymentsReceiptsReportsAndThreeRoleDashboard() throws Exception {
        // 1. Create two apartments (80m² each)
        JsonNode apt1 = createApartment(prefix + "A1");
        JsonNode apt2 = createApartment(prefix + "A2");
        Long apt1Id = apt1.path("id").asLong();
        Long apt2Id = apt2.path("id").asLong();

        // 2. Intake two households with RESIDENT accounts
        JsonNode h1 = intakeHousehold(apt1Id, "H1", "U1");
        JsonNode h2 = intakeHousehold(apt2Id, "H2", "U2");
        Long h1Id = h1.path("id").asLong();
        MockHttpSession u1 = login(prefix + "U1", "secret123");
        MockHttpSession u2 = login(prefix + "U2", "secret123");

        // 3. RESIDENT u1 submits ADD_RESIDENT request -> STAFF approves -> 2 active members in H1
        write(u1, post("/api/residence-requests/add-member"), Map.of(
                "reason", prefix + " Thêm thành viên mới",
                "startDate", LocalDate.now(VN_ZONE).toString(),
                "phone", "0912345678",
                "data", Map.of(
                        "fullName", "Thành viên mới " + prefix,
                        "birthDate", "1995-04-10",
                        "gender", "FEMALE",
                        "relationship", "Vợ",
                        "identityNumber", nextIdentity())))
                .andExpect(status().isCreated());
        Long addReqId = jdbc.queryForObject(
                "select max(id) from residence_requests where household_id=? and request_type='ADD_RESIDENT'",
                Long.class, h1Id);
        write(staff, put("/api/residence-requests/" + addReqId + "/review"), Map.of("approved", true))
                .andExpect(status().isOk());
        mvc.perform(get("/api/households/me").session(u1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members.length()").value(2));

        // 4. Create fee period, configure SERVICE (7000) + MANAGEMENT (5000) = 960,000 VND/apt, start collection
        int offset = PERIOD_OFFSET.incrementAndGet();
        int year = 2036 + (offset / 12);
        int month = (offset % 12) + 1;
        LocalDate dueDate = LocalDate.of(year, month, 18);
        JsonNode period = mapper.readTree(write(admin, post("/api/fee-periods"), Map.of(
                "year", year,
                "month", month,
                "name", prefix + " Kỳ thu E2E",
                "dueDate", dueDate.toString(),
                "expectedEndDate", dueDate.plusDays(10).toString()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsByteArray());
        long periodId = period.path("id").asLong();

        write(staff, post("/api/fee-periods/" + periodId + "/items"), Map.of(
                "feeTypeId", serviceFeeTypeId,
                "unitPrice", 7000))
                .andExpect(status().isCreated());
        write(staff, post("/api/fee-periods/" + periodId + "/items"), Map.of(
                "feeTypeId", managementFeeTypeId,
                "unitPrice", 5000))
                .andExpect(status().isCreated());

        write(staff, post("/api/fee-periods/" + periodId + "/start"), Map.of())
                .andExpect(status().isOk());

        Long h1InvoiceId = jdbc.queryForObject(
                "select id from invoices where fee_period_id=? and apartment_id=?", Long.class, periodId, apt1Id);
        Long h2InvoiceId = jdbc.queryForObject(
                "select id from invoices where fee_period_id=? and apartment_id=?", Long.class, periodId, apt2Id);
        assertThat(h1InvoiceId).isNotNull();
        assertThat(h2InvoiceId).isNotNull();

        // Resident u1 can view own unpaid invoice, u2 cannot enumerate or view h1InvoiceId (404)
        mvc.perform(get("/api/invoices/" + h1InvoiceId).session(u1)).andExpect(status().isOk());
        mvc.perform(get("/api/invoices/" + h1InvoiceId).session(u2)).andExpect(status().isNotFound());

        // 5a. Pay H1 invoice by CASH -> receipt created, status PAID
        write(staff, post("/api/invoices/" + h1InvoiceId + "/cash-payment"), Map.of(
                "requestId", prefix + "-CASH-1",
                "confirmed", true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.receiptId").isNotEmpty());

        // 5b. Pay H2 invoice by QR + HMAC callback -> receipt created, status PAID
        JsonNode qr = mapper.readTree(write(u2, post("/api/invoices/" + h2InvoiceId + "/qr-payment"), Map.of(
                "requestId", prefix + "-QR-OPEN-2"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        String reference = qr.path("providerReference").asText();
        QrCallbackRequest callback = new QrCallbackRequest(
                prefix + "-EVT-SETTLE",
                reference,
                prefix + "-BANK-TX-2",
                new BigDecimal("960000"),
                "VND",
                "SUCCESS");
        String signature = PaymentSignature.sign(callback, "bluemoon-mock-only");
        mvc.perform(post("/api/payments/qr/callback")
                .header("X-Payment-Signature", signature)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(callback)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disposition").value("SETTLED"));

        // 5c. Create voluntary donation campaign & record 2 donations for H1 (same household twice)
        LocalDate today = LocalDate.now(VN_ZONE);
        JsonNode campaign = mapper.readTree(write(admin, post("/api/donation-campaigns"), Map.of(
                "name", prefix + " Quỹ cộng đồng",
                "purpose", "Hoạt động cộng đồng cư dân",
                "startsOn", today.minusDays(1).toString(),
                "endsOn", today.plusDays(15).toString()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        long campaignId = campaign.path("id").asLong();
        write(staff, post("/api/donation-campaigns/" + campaignId + "/donations"), Map.of(
                "householdId", h1Id, "amount", 150000, "note", "Đợt 1"))
                .andExpect(status().isOk());
        write(staff, post("/api/donation-campaigns/" + campaignId + "/donations"), Map.of(
                "householdId", h1Id, "amount", 250000, "note", "Đợt 2"))
                .andExpect(status().isOk());

        // 6. Verify Receipts, Fee Statistics, Cash Flow, Donations, Residency, and 3-Role Dashboard
        mvc.perform(get("/api/receipts").session(admin).param("q", prefix + "A"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
        mvc.perform(get("/api/receipts/me").session(u1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));
        mvc.perform(get("/api/receipts/me").session(u2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mvc.perform(get("/api/invoice-statistics").session(staff).param("feePeriodId", Long.toString(periodId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.totalAmount").value("1920000"))
                .andExpect(jsonPath("$.totals.paidAmount").value("1920000"))
                .andExpect(jsonPath("$.totals.unpaidAmount").value("0"))
                .andExpect(jsonPath("$.totals.collectionRate").value("100.00"));

        mvc.perform(get("/api/invoice-statistics/cash-flow").session(admin)
                .param("fromDate", today.toString())
                .param("toDate", today.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptCount").isNumber());

        JsonNode donationsReport = mapper.readTree(mvc.perform(get("/api/reports/donations").session(staff))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        JsonNode campaignRow = null;
        for (JsonNode item : donationsReport.path("campaigns")) {
            if (Long.toString(campaignId).equals(item.path("id").asText())) {
                campaignRow = item;
                break;
            }
        }
        assertThat(campaignRow).isNotNull();
        assertThat(campaignRow.path("totalAmount").asText()).isEqualTo("400000");
        assertThat(campaignRow.path("distinctHouseholdCount").asLong()).isEqualTo(1L);
        assertThat(campaignRow.path("donationCount").asLong()).isEqualTo(2L);

        mvc.perform(get("/api/reports/residency").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apartments.occupied").isNumber())
                .andExpect(jsonPath("$.residingHouseholds").isNumber())
                .andExpect(jsonPath("$.activeResidents").isNumber());

        // 3-role Dashboard verification
        mvc.perform(get("/api/dashboard").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("MANAGEMENT"));
        mvc.perform(get("/api/dashboard").session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("MANAGEMENT"));
        mvc.perform(get("/api/dashboard").session(u1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("RESIDENT"))
                .andExpect(jsonPath("$.management").doesNotExist())
                .andExpect(jsonPath("$.resident.apartmentCode").value((prefix + "A1").toUpperCase(java.util.Locale.ROOT)))
                .andExpect(jsonPath("$.resident.activeMemberCount").value(2))
                .andExpect(jsonPath("$.resident.unpaidInvoiceCount").value(0))
                .andExpect(jsonPath("$.resident.recentReceipts.length()").value(3));

        // RESIDENT isolation on management reports
        mvc.perform(get("/api/invoice-statistics").session(u1)).andExpect(status().isForbidden());
        mvc.perform(get("/api/reports/donations").session(u1)).andExpect(status().isForbidden());
        mvc.perform(get("/api/reports/residency").session(u1)).andExpect(status().isForbidden());
    }

    private Long ensureFeeType(String code, String fallbackName) {
        List<Long> existing = jdbc.queryForList("select id from fee_types where code=?", Long.class, code);
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        jdbc.update("insert into fee_types(code,name) values(?,?)", code, prefix + " " + fallbackName);
        return jdbc.queryForObject("select id from fee_types where code=?", Long.class, code);
    }

    private JsonNode createApartment(String code) throws Exception {
        var res = write(admin, post("/api/apartments"), Map.of(
                "code", code, "floor", 5, "area", new BigDecimal("80.00")))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(res.getResponse().getContentAsByteArray());
    }

    private JsonNode intakeHousehold(Long apartmentId, String suffix, String usernameSuffix) throws Exception {
        var res = write(admin, post("/api/households"), Map.of(
                "apartmentId", apartmentId,
                "moveInDate", LocalDate.now(VN_ZONE).minusDays(10).toString(),
                "representative", Map.of(
                        "fullName", "Chủ hộ " + suffix,
                        "birthDate", "1985-03-15",
                        "gender", "MALE",
                        "phone", "0900111222",
                        "identityNumber", nextIdentity()),
                "account", Map.of(
                        "username", prefix + usernameSuffix,
                        "password", "secret123",
                        "email", prefix + usernameSuffix + "@example.test"),
                "members", List.of()))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(res.getResponse().getContentAsByteArray());
    }

    private String nextIdentity() {
        return String.format("07%010d", IDENTITY_SEQ.incrementAndGet() % 10_000_000_000L);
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
}
