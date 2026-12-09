package com.bluemoon;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
class DonationIntegrationTest {
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final AtomicLong IDENTITY_SEQ =
            new AtomicLong((System.currentTimeMillis() % 6_000_000_000L) + 3_000_000_000L);

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;

    String prefix;
    MockHttpSession admin;
    MockHttpSession staff;

    @BeforeEach
    void setup() throws Exception {
        prefix = "P13" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        admin = login("test_admin", "Admin-Test-Only-2026");
        staff = login("test_staff", "Staff-Test-Only-2026");
    }

    @AfterEach
    void cleanup() {
        jdbc.update("delete r from receipts r join apartments a on a.id=r.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete r from receipts r join donation_campaigns c on c.id=r.donation_campaign_id where c.code like ? or c.name like ?", prefix + "%", prefix + "%");
        jdbc.update("delete from donation_campaigns where code like ? or name like ?", prefix + "%", prefix + "%");
        jdbc.update("delete rr from residence_registrations rr join households h on rr.household_id=h.id join apartments a on a.id=h.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete e from residence_events e join households h on e.household_id=h.id join apartments a on a.id=h.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete e from residence_events e join apartments a on a.id=e.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete q from residence_requests q join households h on q.household_id=h.id join apartments a on a.id=h.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete r from residents r join households h on h.id=r.household_id join apartments a on a.id=h.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete h from households h join apartments a on a.id=h.apartment_id where a.code like ?", prefix + "%");
        jdbc.update("delete from apartments where code like ?", prefix + "%");
        jdbc.update("delete from users where username like ?", prefix + "%");
    }

    String nextIdentity() {
        return String.format("09%010d", IDENTITY_SEQ.incrementAndGet() % 10_000_000_000L);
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

    JsonNode intakeHousehold(String suffix) throws Exception {
        String aptCode = prefix + suffix;
        jdbc.update("insert into apartments(code,floor,area,created_at,updated_at) values(?,4,78,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))", aptCode);
        Long apartmentId = jdbc.queryForObject("select id from apartments where code=?", Long.class, aptCode);
        LocalDate moveIn = LocalDate.now(VN_ZONE).minusDays(20);
        var result = write(admin, post("/api/households"), Map.of(
                "apartmentId", apartmentId,
                "moveInDate", moveIn.toString(),
                "representative", Map.of(
                        "fullName", "Chủ hộ " + suffix,
                        "birthDate", "1985-03-10",
                        "gender", "MALE",
                        "phone", "0901222333",
                        "identityNumber", nextIdentity()),
                "account", Map.of(
                        "username", prefix + suffix,
                        "password", "secret123",
                        "email", prefix + suffix + "@example.test"),
                "members", List.of()))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsByteArray());
    }

    JsonNode createCampaign(MockHttpSession session, String code, String name, LocalDate startsOn, LocalDate endsOn) throws Exception {
        var body = code == null
                ? Map.of("name", name, "purpose", "Mục đích " + name, "startsOn", startsOn.toString(), "endsOn", endsOn.toString())
                : Map.of("code", code, "name", name, "purpose", "Mục đích " + name, "startsOn", startsOn.toString(), "endsOn", endsOn.toString());
        var res = write(session, post("/api/donation-campaigns"), body)
                .andExpect(status().isOk())
                .andReturn();
        return mapper.readTree(res.getResponse().getContentAsByteArray());
    }

    @Test
    void campaignLifecyclePermissionsAndValidations() throws Exception {
        var h = intakeHousehold("PERM");
        var resident = login(prefix + "PERM", "secret123");
        LocalDate today = LocalDate.now(VN_ZONE);

        // Invalid date order endsOn < startsOn -> 400
        write(admin, post("/api/donation-campaigns"), Map.of(
                "name", prefix + " BadDates",
                "purpose", "Invalid range",
                "startsOn", today.plusDays(5).toString(),
                "endsOn", today.plusDays(2).toString()))
                .andExpect(status().isBadRequest());

        // Create campaign with explicit code by ADMIN -> 200, duplicate code -> 409
        String explicitCode = prefix + "-C1";
        var created = createCampaign(admin, explicitCode, prefix + " Quỹ Khuyến Học", today, today.plusDays(14));
        long campaignId = created.path("id").asLong();
        assertThat(created.path("code").asText()).isEqualTo(explicitCode);
        assertThat(created.path("status").asText()).isEqualTo("OPEN");

        write(staff, post("/api/donation-campaigns"), Map.of(
                "code", explicitCode,
                "name", prefix + " Trùng mã",
                "purpose", "Duplicate code",
                "startsOn", today.toString(),
                "endsOn", today.plusDays(3).toString()))
                .andExpect(status().isConflict());

        // STAFF edits OPEN campaign
        write(staff, put("/api/donation-campaigns/" + campaignId), Map.of(
                "name", prefix + " Quỹ Khuyến Học 2026",
                "purpose", "Hỗ trợ học sinh giỏi",
                "startsOn", today.toString(),
                "endsOn", today.plusDays(21).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(prefix + " Quỹ Khuyến Học 2026"));

        // RESIDENT blocked from create / update / close / donate / statistics -> 403
        write(resident, post("/api/donation-campaigns"), Map.of(
                "name", prefix + " ResidentAttempt",
                "purpose", "No permission",
                "startsOn", today.toString(),
                "endsOn", today.plusDays(5).toString()))
                .andExpect(status().isForbidden());
        write(resident, put("/api/donation-campaigns/" + campaignId), Map.of(
                "name", prefix + " ResidentEdit",
                "purpose", "No permission",
                "startsOn", today.toString(),
                "endsOn", today.plusDays(5).toString()))
                .andExpect(status().isForbidden());
        write(resident, post("/api/donation-campaigns/" + campaignId + "/close"), Map.of())
                .andExpect(status().isForbidden());
        write(resident, post("/api/donation-campaigns/" + campaignId + "/donations"), Map.of(
                "householdId", h.path("id").asLong(),
                "amount", 100000L))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/donation-campaigns/" + campaignId + "/statistics").session(resident))
                .andExpect(status().isForbidden());

        // STAFF closes campaign -> status CLOSED, further edit rejected
        write(staff, post("/api/donation-campaigns/" + campaignId + "/close"), Map.of())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        write(admin, put("/api/donation-campaigns/" + campaignId), Map.of(
                "name", prefix + " After Close",
                "purpose", "Should fail",
                "startsOn", today.toString(),
                "endsOn", today.plusDays(10).toString()))
                .andExpect(status().isConflict());

        // Filtering by status & q returns the closed campaign for management
        mvc.perform(get("/api/donation-campaigns").session(admin)
                .param("status", "CLOSED")
                .param("q", explicitCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(campaignId));
    }

    @Test
    void multipleCashDonationsInSameCampaignProduceReceiptsWithoutHouseholdDebt() throws Exception {
        var donor = intakeHousehold("DON1");
        var nonDonor = intakeHousehold("NON1");
        long donorId = donor.path("id").asLong();
        long nonDonorId = nonDonor.path("id").asLong();
        LocalDate today = LocalDate.now(VN_ZONE);

        var campaign = createCampaign(admin, null, prefix + " Quỹ Lũ Lụt", today.minusDays(1), today.plusDays(10));
        long campaignId = campaign.path("id").asLong();

        // Contribute twice for the exact same household in the same campaign
        var r1Res = write(staff, post("/api/donation-campaigns/" + campaignId + "/donations"), Map.of(
                "householdId", donorId,
                "amount", 200000L,
                "note", "Đóng góp lần 1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptType").value("DONATION"))
                .andExpect(jsonPath("$.paymentMethod").value("CASH"))
                .andExpect(jsonPath("$.amount").value(200000L))
                .andReturn();
        var r2Res = write(admin, post("/api/donation-campaigns/" + campaignId + "/donations"), Map.of(
                "householdId", donorId,
                "amount", 300000L,
                "note", "Đóng góp bổ sung"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptType").value("DONATION"))
                .andExpect(jsonPath("$.amount").value(300000L))
                .andReturn();

        JsonNode r1 = mapper.readTree(r1Res.getResponse().getContentAsByteArray());
        JsonNode r2 = mapper.readTree(r2Res.getResponse().getContentAsByteArray());
        assertThat(r1.path("receiptCode").asText()).isNotEqualTo(r2.path("receiptCode").asText());
        assertThat(r1.path("invoiceId").isNull()).isTrue();

        // Non-contributing household incurs zero invoices/debt and zero receipts
        assertThat(jdbc.queryForObject("select count(*) from invoices where household_id=?", Integer.class, nonDonorId))
                .isZero();
        assertThat(jdbc.queryForObject("select count(*) from invoices where household_id=?", Integer.class, donorId))
                .isZero();
        assertThat(jdbc.queryForObject("select count(*) from receipts where household_id=?", Integer.class, nonDonorId))
                .isZero();
    }

    @Test
    void rejectsInvalidDonationEdgeCases() throws Exception {
        var activeHousehold = intakeHousehold("EDGE1");
        var movedOutHousehold = intakeHousehold("EDGE2");
        long activeId = activeHousehold.path("id").asLong();
        long movedOutId = movedOutHousehold.path("id").asLong();
        LocalDate today = LocalDate.now(VN_ZONE);

        var openCampaign = createCampaign(admin, null, prefix + " Đợt Mở", today.minusDays(2), today.plusDays(5));
        long openId = openCampaign.path("id").asLong();

        var expiredCampaign = createCampaign(admin, null, prefix + " Đợt Hết Hạn", today.minusDays(10), today.minusDays(1));
        long expiredId = expiredCampaign.path("id").asLong();

        var closedCampaign = createCampaign(admin, null, prefix + " Đợt Đóng", today.minusDays(2), today.plusDays(5));
        long closedId = closedCampaign.path("id").asLong();
        write(admin, post("/api/donation-campaigns/" + closedId + "/close"), Map.of())
                .andExpect(status().isOk());

        // Reject amount <= 0
        write(staff, post("/api/donation-campaigns/" + openId + "/donations"), Map.of(
                "householdId", activeId,
                "amount", 0L))
                .andExpect(status().isBadRequest());
        write(staff, post("/api/donation-campaigns/" + openId + "/donations"), Map.of(
                "householdId", activeId,
                "amount", -50000L))
                .andExpect(status().isBadRequest());

        // Reject closed campaign & expired campaign
        write(staff, post("/api/donation-campaigns/" + closedId + "/donations"), Map.of(
                "householdId", activeId,
                "amount", 100000L))
                .andExpect(status().isConflict());
        write(staff, post("/api/donation-campaigns/" + expiredId + "/donations"), Map.of(
                "householdId", activeId,
                "amount", 100000L))
                .andExpect(status().isConflict());

        // Move household out -> reject donation for moved-out household
        write(admin, post("/api/households/" + movedOutId + "/move-out"), Map.of(
                "moveOutDate", today.toString(),
                "reason", "Chuyển căn hộ"))
                .andExpect(status().isOk());
        write(staff, post("/api/donation-campaigns/" + openId + "/donations"), Map.of(
                "householdId", movedOutId,
                "amount", 100000L))
                .andExpect(status().isConflict());
    }

    @Test
    void donationStatisticsAndDetailListCountDistinctHouseholds() throws Exception {
        var h1 = intakeHousehold("STAT1");
        var h2 = intakeHousehold("STAT2");
        long h1Id = h1.path("id").asLong();
        long h2Id = h2.path("id").asLong();
        LocalDate today = LocalDate.now(VN_ZONE);

        var campaign = createCampaign(admin, null, prefix + " Thống Kê", today.minusDays(1), today.plusDays(7));
        long campaignId = campaign.path("id").asLong();

        mvc.perform(get("/api/donation-campaigns/" + campaignId + "/statistics").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(0L))
                .andExpect(jsonPath("$.householdCount").value(0L))
                .andExpect(jsonPath("$.receiptCount").value(0L));

        write(staff, post("/api/donation-campaigns/" + campaignId + "/donations"), Map.of(
                "householdId", h1Id, "amount", 200000L)).andExpect(status().isOk());
        write(staff, post("/api/donation-campaigns/" + campaignId + "/donations"), Map.of(
                "householdId", h1Id, "amount", 300000L)).andExpect(status().isOk());
        write(admin, post("/api/donation-campaigns/" + campaignId + "/donations"), Map.of(
                "householdId", h2Id, "amount", 500000L)).andExpect(status().isOk());

        mvc.perform(get("/api/donation-campaigns/" + campaignId + "/statistics").session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(1000000L))
                .andExpect(jsonPath("$.householdCount").value(2L))
                .andExpect(jsonPath("$.receiptCount").value(3L));

        mvc.perform(get("/api/donation-campaigns/" + campaignId + "/donations").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void residentDataIsolationAndOpenCampaignVisibility() throws Exception {
        var hA = intakeHousehold("RESA");
        var hB = intakeHousehold("RESB");
        long hAId = hA.path("id").asLong();
        long hBId = hB.path("id").asLong();
        LocalDate today = LocalDate.now(VN_ZONE);

        var openCampaign = createCampaign(admin, null, prefix + " Đợt A Mở", today, today.plusDays(10));
        long openId = openCampaign.path("id").asLong();

        var closedCampaign = createCampaign(admin, null, prefix + " Đợt Đã Đóng", today, today.plusDays(10));
        long closedId = closedCampaign.path("id").asLong();
        write(admin, post("/api/donation-campaigns/" + closedId + "/close"), Map.of())
                .andExpect(status().isOk());

        var recARes = write(staff, post("/api/donation-campaigns/" + openId + "/donations"), Map.of(
                "householdId", hAId, "amount", 250000L, "note", "Hộ A"))
                .andExpect(status().isOk()).andReturn();
        var recBRes = write(staff, post("/api/donation-campaigns/" + openId + "/donations"), Map.of(
                "householdId", hBId, "amount", 450000L, "note", "Hộ B"))
                .andExpect(status().isOk()).andReturn();
        long recAId = mapper.readTree(recARes.getResponse().getContentAsByteArray()).path("id").asLong();
        long recBId = mapper.readTree(recBRes.getResponse().getContentAsByteArray()).path("id").asLong();

        var residentA = login(prefix + "RESA", "secret123");

        // Resident A sees only OPEN campaigns (CLOSED request returns 0 items)
        mvc.perform(get("/api/donation-campaigns").session(residentA)
                .param("q", prefix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(openId));
        mvc.perform(get("/api/donation-campaigns").session(residentA)
                .param("status", "CLOSED")
                .param("q", prefix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Resident A sees ONLY own household donation receipt in campaign donations & /api/receipts
        mvc.perform(get("/api/donation-campaigns/" + openId + "/donations").session(residentA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(String.valueOf(recAId)));

        mvc.perform(get("/api/receipts").session(residentA)
                .param("receiptType", "DONATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(String.valueOf(recAId)));

        // Resident A blocked (403) when querying household B's donations or receipt B
        mvc.perform(get("/api/donation-campaigns/" + openId + "/donations").session(residentA)
                .param("householdId", String.valueOf(hBId)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/receipts").session(residentA)
                .param("householdId", String.valueOf(hBId)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/receipts/" + recBId).session(residentA))
                .andExpect(status().isForbidden());
    }

    @Test
    void supportsQrGenerationMockSettleAndAdminQrDonation() throws Exception {
        var hA = intakeHousehold("QRA");
        var hB = intakeHousehold("QRB");
        long hAId = hA.path("id").asLong();
        long hBId = hB.path("id").asLong();
        LocalDate today = LocalDate.now(VN_ZONE);

        var openCampaign = createCampaign(admin, null, prefix + " Quỹ QR", today, today.plusDays(10));
        long campaignId = openCampaign.path("id").asLong();
        var residentA = login(prefix + "QRA", "secret123");

        mvc.perform(get("/api/donation-campaigns/" + campaignId + "/qr").session(residentA)
                .param("amount", "150000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.campaignId").value(String.valueOf(campaignId)))
                .andExpect(jsonPath("$.householdId").value(String.valueOf(hAId)))
                .andExpect(jsonPath("$.amount").value(150000))
                .andExpect(jsonPath("$.mockEnabled").value(true));

        mvc.perform(get("/api/donation-campaigns/" + campaignId + "/qr").session(residentA)
                .param("householdId", String.valueOf(hBId))
                .param("amount", "150000"))
                .andExpect(status().isForbidden());

        write(residentA, post("/api/donation-campaigns/" + campaignId + "/qr-mock-settle"), Map.of(
                "amount", 150000L,
                "note", "Cư dân chuyển khoản QR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptType").value("DONATION"))
                .andExpect(jsonPath("$.paymentMethod").value("QR"))
                .andExpect(jsonPath("$.amount").value(150000));

        write(staff, post("/api/donation-campaigns/" + campaignId + "/donations"), Map.of(
                "householdId", hBId,
                "amount", 300000L,
                "paymentMethod", "QR",
                "note", "Nhân viên xác nhận chuyển khoản QR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptType").value("DONATION"))
                .andExpect(jsonPath("$.paymentMethod").value("QR"))
                .andExpect(jsonPath("$.amount").value(300000));
    }
}
