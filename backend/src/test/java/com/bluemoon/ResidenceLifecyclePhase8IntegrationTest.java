package com.bluemoon;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class ResidenceLifecyclePhase8IntegrationTest {
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final AtomicLong IDENTITY_SEQ =
            new AtomicLong((System.currentTimeMillis() % 7_000_000_000L) + 1_000_000_000L);

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;

    String prefix;
    MockHttpSession admin;
    MockHttpSession staff;

    @BeforeEach
    void setup() throws Exception {
        prefix = "P8" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        admin = login("test_admin", "Admin-Test-Only-2026");
        staff = login("test_staff", "Staff-Test-Only-2026");
    }

    @AfterEach
    void cleanup() {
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
        return String.format("07%010d", IDENTITY_SEQ.incrementAndGet() % 10_000_000_000L);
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

    JsonNode intakeWithMember(String suffix) throws Exception {
        jdbc.update("insert into apartments(code,floor,area,created_at,updated_at) values(?,2,75,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))", prefix + suffix);
        Long apartmentId = jdbc.queryForObject("select id from apartments where code=?", Long.class, prefix + suffix);
        LocalDate moveIn = LocalDate.now(VN_ZONE).minusDays(10);
        var result = write(admin, post("/api/households"), Map.of(
                "apartmentId", apartmentId,
                "moveInDate", moveIn.toString(),
                "representative", Map.of(
                        "fullName", "Head " + suffix,
                        "birthDate", "1988-02-02",
                        "gender", "MALE",
                        "phone", "0900000101",
                        "identityNumber", nextIdentity()),
                "account", Map.of("username", prefix + suffix, "password", "secret123", "email", "rep@example.test"),
                "members", List.of(Map.of(
                        "fullName", "Member " + suffix,
                        "birthDate", "2008-06-15",
                        "gender", "FEMALE",
                        "relationship", "Con",
                        "identityNumber", nextIdentity()))))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsByteArray());
    }

    Long nonHeadMemberId(JsonNode household) {
        for (JsonNode member : household.path("members")) {
            if (!member.path("representative").asBoolean()) {
                return member.path("id").asLong();
            }
        }
        throw new IllegalStateException("Expected non-head member");
    }

    @Test
    void permanentResidenceAndTemporaryAbsenceCoexistAndRespectHouseholdIsolation() throws Exception {
        var own = intakeWithMember("REG1");
        var other = intakeWithMember("REG2");
        var residentSession = login(prefix + "REG1", "secret123");
        Long memberId = nonHeadMemberId(own);
        LocalDate today = LocalDate.now(VN_ZONE);

        write(residentSession, post("/api/residence-requests/registrations"), Map.of(
                "registrationType", "PERMANENT_RESIDENCE",
                "residentId", memberId,
                "startDate", today.minusDays(5).toString(),
                "addressOrDestination", "123 Nguyen Trai, Ha Noi",
                "reason", "Đăng ký thường trú ổn định"))
                .andExpect(status().isCreated());

        Long permReqId = jdbc.queryForObject(
                "select max(id) from residence_requests where household_id=? and request_type='PERMANENT_RESIDENCE'",
                Long.class, own.path("id").asLong());
        // Admin/Staff listing, statistics, and search endpoints used by ResidenceRequestsPage must succeed cleanly.
        mvc.perform(get("/api/residence-requests/statistics").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.PENDING").isNumber());
        mvc.perform(get("/api/residence-requests").session(admin)
                .param("requestType", "PERMANENT_RESIDENCE")
                .param("q", "thường trú"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(permReqId.toString()))
                .andExpect(jsonPath("$[0].requestType").value("PERMANENT_RESIDENCE"));
        write(staff, put("/api/residence-requests/" + permReqId + "/review"), Map.of("approved", true))
                .andExpect(status().isOk());

        // Same resident can simultaneously register TEMPORARY_ABSENCE while keeping PERMANENT_RESIDENCE active and resident active.
        write(residentSession, post("/api/residence-requests/registrations"), Map.of(
                "registrationType", "TEMPORARY_ABSENCE",
                "residentId", memberId,
                "startDate", today.minusDays(1).toString(),
                "endDate", today.plusDays(14).toString(),
                "addressOrDestination", "Da Nang",
                "reason", "Đi công tác ngắn hạn"))
                .andExpect(status().isCreated());

        Long absReqId = jdbc.queryForObject(
                "select max(id) from residence_requests where household_id=? and request_type='TEMPORARY_ABSENCE'",
                Long.class, own.path("id").asLong());
        write(staff, put("/api/residence-requests/" + absReqId + "/review"), Map.of("approved", true))
                .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select active from residents where id=?", Boolean.class, memberId)).isTrue();
        assertThat(jdbc.queryForObject(
                "select count(*) from residence_registrations where resident_id=? and status='ACTIVE'",
                Integer.class, memberId)).isEqualTo(2);

        // Resident isolation & read-only enforcement (1 intake head permanent registration + 2 member registrations = 3)
        mvc.perform(get("/api/residence-registrations").session(residentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));
        mvc.perform(get("/api/residence-registrations")
                .session(residentSession)
                .param("householdId", other.path("id").asText()))
                .andExpect(status().isForbidden());
        write(residentSession, post("/api/residence-registrations"), Map.of(
                "residentId", memberId,
                "registrationType", "PERMANENT_RESIDENCE",
                "startDate", today.toString(),
                "reason", "Bypass attempt"))
                .andExpect(status().isForbidden());

        // Dynamic date-based effective state check
        mvc.perform(get("/api/residence-registrations")
                .session(staff)
                .param("residentId", String.valueOf(memberId))
                .param("asOfDate", today.plusDays(30).toString())
                .param("effectiveState", "EXPIRED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].registrationType").value("TEMPORARY_ABSENCE"));
    }

    @Test
    void registrationRejectsInvalidDatesAndOverlapsAndSupportsNewTempGuestAndEnd() throws Exception {
        var own = intakeWithMember("GUEST");
        var residentSession = login(prefix + "GUEST", "secret123");
        Long householdId = own.path("id").asLong();
        Long memberId = nonHeadMemberId(own);
        LocalDate today = LocalDate.now(VN_ZONE);

        // Invalid date range & missing endDate on temp types
        write(admin, post("/api/residence-registrations"), Map.of(
                "residentId", memberId,
                "registrationType", "TEMPORARY_ABSENCE",
                "startDate", today.toString(),
                "reason", "Thiếu ngày kết thúc"))
                .andExpect(status().isBadRequest());
        write(admin, post("/api/residence-registrations"), Map.of(
                "residentId", memberId,
                "registrationType", "TEMPORARY_ABSENCE",
                "startDate", today.plusDays(5).toString(),
                "endDate", today.plusDays(2).toString(),
                "reason", "Ngày không hợp lệ"))
                .andExpect(status().isBadRequest());

        // Atomic new temporary resident via resident request approval
        String guestIdentity = nextIdentity();
        write(residentSession, post("/api/residence-requests/registrations"), Map.of(
                "registrationType", "TEMPORARY_RESIDENCE",
                "newResident", Map.of(
                        "fullName", "Khach Tam Tru",
                        "birthDate", "1995-03-20",
                        "gender", "FEMALE",
                        "relationship", "Bạn",
                        "identityNumber", guestIdentity,
                        "phone", "0912345678",
                        "note", "Ở tạm 30 ngày"),
                "startDate", today.toString(),
                "endDate", today.plusDays(30).toString(),
                "addressOrDestination", "Hai Phong",
                "reason", "Đón người thân tạm trú"))
                .andExpect(status().isCreated());

        Long tempReqId = jdbc.queryForObject(
                "select max(id) from residence_requests where household_id=? and request_type='TEMPORARY_RESIDENCE'",
                Long.class, householdId);
        int userCountBefore = jdbc.queryForObject("select count(*) from users", Integer.class);
        write(staff, put("/api/residence-requests/" + tempReqId + "/review"), Map.of("approved", true))
                .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select count(*) from users", Integer.class)).isEqualTo(userCountBefore);
        Long guestId = jdbc.queryForObject("select id from residents where identity_number=?", Long.class, guestIdentity);
        assertThat(guestId).isNotNull();

        // Overlapping TEMPORARY_RESIDENCE on the new guest must return 409 Conflict
        write(admin, post("/api/residence-registrations"), Map.of(
                "residentId", guestId,
                "registrationType", "TEMPORARY_RESIDENCE",
                "startDate", today.plusDays(10).toString(),
                "endDate", today.plusDays(40).toString(),
                "reason", "Trùng thời gian"))
                .andExpect(status().isConflict());

        // Adjacent non-overlapping TEMPORARY_RESIDENCE succeeds
        write(admin, post("/api/residence-registrations"), Map.of(
                "residentId", guestId,
                "registrationType", "TEMPORARY_RESIDENCE",
                "startDate", today.plusDays(31).toString(),
                "endDate", today.plusDays(60).toString(),
                "reason", "Gia hạn nối tiếp"))
                .andExpect(status().isCreated());

        Long firstRegId = jdbc.queryForObject(
                "select min(id) from residence_registrations where resident_id=?", Long.class, guestId);
        write(staff, post("/api/residence-registrations/" + firstRegId + "/end"), Map.of(
                "effectiveDate", today.plusDays(5).toString(),
                "reason", "Khách kết thúc tạm trú sớm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENDED"))
                .andExpect(jsonPath("$.endedByName").isNotEmpty());

        assertThat(jdbc.queryForObject(
                "select count(*) from residence_events where resident_id=? and event_type='END_REGISTRATION'",
                Integer.class, guestId)).isEqualTo(1);
    }

    @Test
    void removeMemberAndChangeRepresentativeRequestsExecuteAtomicallyAndRevokeOldHead() throws Exception {
        var own = intakeWithMember("LIFE");
        var residentSession = login(prefix + "LIFE", "secret123");
        Long householdId = own.path("id").asLong();
        Long memberId = nonHeadMemberId(own);
        LocalDate today = LocalDate.now(VN_ZONE);

        // Give member both PERMANENT_RESIDENCE and TEMPORARY_ABSENCE first
        write(admin, post("/api/residence-registrations"), Map.of(
                "residentId", memberId,
                "registrationType", "PERMANENT_RESIDENCE",
                "startDate", today.minusDays(8).toString(),
                "reason", "Thường trú ban đầu"))
                .andExpect(status().isCreated());
        write(admin, post("/api/residence-registrations"), Map.of(
                "residentId", memberId,
                "registrationType", "TEMPORARY_ABSENCE",
                "startDate", today.minusDays(2).toString(),
                "endDate", today.plusDays(10).toString(),
                "reason", "Tạm vắng trước khi rời hộ"))
                .andExpect(status().isCreated());

        // Add second non-head member so we can move out first one, then transfer HEAD to second one
        String member2IdNumber = nextIdentity();
        var secondRes = write(admin, post("/api/residents"), Map.of(
                "householdId", householdId,
                "fullName", "Member Two",
                "birthDate", "2002-04-04",
                "gender", "MALE",
                "relationship", "Em trai",
                "identityNumber", member2IdNumber))
                .andExpect(status().isCreated()).andReturn();
        Long member2Id = mapper.readTree(secondRes.getResponse().getContentAsByteArray()).path("id").asLong();

        // Request remove-member -> approval deactivates member & closes temp absence, keeps permanent history
        write(residentSession, post("/api/residence-requests/remove-member"), Map.of(
                "residentId", memberId,
                "effectiveDate", today.toString(),
                "reason", "Thành viên chuyển đi nơi khác"))
                .andExpect(status().isCreated());
        Long removeReqId = jdbc.queryForObject(
                "select max(id) from residence_requests where household_id=? and request_type='REMOVE_RESIDENT'",
                Long.class, householdId);
        write(staff, put("/api/residence-requests/" + removeReqId + "/review"), Map.of("approved", true))
                .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select active from residents where id=?", Boolean.class, memberId)).isFalse();
        assertThat(jdbc.queryForObject(
                "select status from residence_registrations where resident_id=? and registration_type='TEMPORARY_ABSENCE'",
                String.class, memberId)).isEqualTo("ENDED");
        assertThat(jdbc.queryForObject(
                "select status from residence_registrations where resident_id=? and registration_type='PERMANENT_RESIDENCE'",
                String.class, memberId)).isEqualTo("ACTIVE");

        // Request change-representative -> approval requires new account
        write(residentSession, post("/api/residence-requests/change-representative"), Map.of(
                "residentId", member2Id,
                "previousHeadMoveOut", false,
                "previousHeadRelationship", "Anh trai",
                "effectiveDate", today.toString(),
                "reason", "Bàn giao chủ hộ"))
                .andExpect(status().isCreated());
        Long repReqId = jdbc.queryForObject(
                "select max(id) from residence_requests where household_id=? and request_type='CHANGE_REPRESENTATIVE'",
                Long.class, householdId);

        write(admin, put("/api/residence-requests/" + repReqId + "/review"), Map.of("approved", true))
                .andExpect(status().isBadRequest());

        String nextUsername = prefix + "NEWHEAD";
        write(admin, put("/api/residence-requests/" + repReqId + "/review"), Map.of(
                "approved", true,
                "account", Map.of("username", nextUsername, "password", "newpass123", "email", "new@example.test"),
                "note", "Đã kiểm tra hồ sơ ủy quyền"))
                .andExpect(status().isOk());

        // Old head session is revoked immediately; new head logs in cleanly
        mvc.perform(get("/api/households/me").session(residentSession)).andExpect(status().isUnauthorized());
        var newHeadSession = login(nextUsername, "newpass123");
        mvc.perform(get("/api/households/me").session(newHeadSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.representative.id").value(member2Id.toString()));
    }

    @Test
    void moveOutHouseholdRequestRejectsFutureDateUntilConfirmedTodayAndClosesRegistrations() throws Exception {
        var own = intakeWithMember("MOVE");
        var residentSession = login(prefix + "MOVE", "secret123");
        Long householdId = own.path("id").asLong();
        Long memberId = nonHeadMemberId(own);
        LocalDate today = LocalDate.now(VN_ZONE);

        write(admin, post("/api/residence-registrations"), Map.of(
                "residentId", memberId,
                "registrationType", "TEMPORARY_ABSENCE",
                "startDate", today.minusDays(1).toString(),
                "endDate", today.plusDays(20).toString(),
                "reason", "Đang tạm vắng"))
                .andExpect(status().isCreated());

        // T14: resident can propose future planned date
        write(residentSession, post("/api/residence-requests/move-out-household"), Map.of(
                "moveOutDate", today.plusDays(7).toString(),
                "reason", "Dự kiến chuyển căn sang quận khác"))
                .andExpect(status().isCreated());

        Long moveReqId = jdbc.queryForObject(
                "select max(id) from residence_requests where household_id=? and request_type='MOVE_OUT_HOUSEHOLD'",
                Long.class, householdId);

        // Manager cannot finalize future move-out date -> stays PENDING
        write(staff, put("/api/residence-requests/" + moveReqId + "/review"), Map.of("approved", true))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select status from residence_requests where id=?", String.class, moveReqId))
                .isEqualTo("PENDING");

        // Manager confirms actual move-out on today -> succeeds atomically
        write(staff, put("/api/residence-requests/" + moveReqId + "/review"), Map.of(
                "approved", true,
                "effectiveDate", today.toString(),
                "note", "Đã bàn giao căn hộ thực tế"))
                .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select move_out_date from households where id=?", LocalDate.class, householdId))
                .isEqualTo(today);
        assertThat(jdbc.queryForObject(
                "select status from residence_registrations where resident_id=? and registration_type='TEMPORARY_ABSENCE'",
                String.class, memberId)).isEqualTo("ENDED");
        mvc.perform(get("/api/households/me").session(residentSession)).andExpect(status().isUnauthorized());

        // Global residence events search works for staff/admin, validates dates, and blocks active resident
        mvc.perform(get("/api/residence-events")
                .session(staff)
                .param("householdId", householdId.toString())
                .param("eventType", "END_REGISTRATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/residence-events")
                .session(staff)
                .param("fromDate", today.plusDays(1).toString())
                .param("toDate", today.toString()))
                .andExpect(status().isBadRequest());

        intakeWithMember("EVT");
        var activeResidentSession = login(prefix + "EVT", "secret123");
        mvc.perform(get("/api/residence-events").session(activeResidentSession)).andExpect(status().isForbidden());
    }

    @Test
    void concurrentOverlappingRegistrationAllowsOnlyOneCreation() throws Exception {
        var own = intakeWithMember("RACE");
        Long memberId = nonHeadMemberId(own);
        LocalDate today = LocalDate.now(VN_ZONE);
        var barrier = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var payload = Map.of(
                    "residentId", memberId,
                    "registrationType", "TEMPORARY_ABSENCE",
                    "startDate", today.toString(),
                    "endDate", today.plusDays(15).toString(),
                    "reason", "Gửi song song cùng loại");
            Future<Integer> f1 = pool.submit(() -> {
                barrier.await();
                return write(admin, post("/api/residence-registrations"), payload)
                        .andReturn().getResponse().getStatus();
            });
            Future<Integer> f2 = pool.submit(() -> {
                barrier.await();
                return write(staff, post("/api/residence-registrations"), payload)
                        .andReturn().getResponse().getStatus();
            });
            assertThat(List.of(f1.get(), f2.get())).containsExactlyInAnyOrder(201, 409);
            assertThat(jdbc.queryForObject(
                    "select count(*) from residence_registrations where resident_id=? and registration_type='TEMPORARY_ABSENCE' and status='ACTIVE'",
                    Integer.class, memberId)).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }
}
