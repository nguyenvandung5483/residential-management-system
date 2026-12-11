package com.bluemoon;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.dto.CreateHouseholdRequest;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.household.service.HouseholdService;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
class HouseholdResidentIntegrationTest {
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired HouseholdRepository households;
    @Autowired HouseholdService householdService;
    @Autowired UserRepository users;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;
    @MockitoSpyBean ResidentRepository residents;

    private String prefix;
    private MockHttpSession admin;
    private MockHttpSession staff;

    @BeforeEach
    void setup() throws Exception {
        prefix = "T7" + UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase(Locale.ROOT);
        admin = login("test_admin", "Admin-Test-Only-2026");
        staff = login("test_staff", "Staff-Test-Only-2026");
    }

    @AfterEach
    void cleanup() {
        Mockito.reset(residents);
        jdbc.update("delete e from residence_events e join households h on e.household_id = h.id join apartments a on h.apartment_id = a.id where left(a.code, ?) = ?",
                prefix.length(), prefix);
        jdbc.update("delete e from residence_events e join apartments a on e.apartment_id = a.id where left(a.code, ?) = ?",
                prefix.length(), prefix);
        jdbc.update("delete q from residence_requests q join households h on q.household_id = h.id join apartments a on h.apartment_id = a.id where left(a.code, ?) = ?",
                prefix.length(), prefix);
        jdbc.update("delete rr from residence_registrations rr join households h on rr.household_id = h.id join apartments a on h.apartment_id = a.id where left(a.code, ?) = ?",
                prefix.length(), prefix);
        jdbc.update("delete r from residents r join households h on r.household_id = h.id join apartments a on h.apartment_id = a.id where left(a.code, ?) = ?",
                prefix.length(), prefix);
        jdbc.update("delete h from households h join apartments a on h.apartment_id = a.id where left(a.code, ?) = ?",
                prefix.length(), prefix);
        jdbc.update("delete from apartments where left(code, ?) = ?", prefix.length(), prefix);
        jdbc.update("delete from users where left(username, ?) = ?", prefix.length(), prefix);
    }

    private Long insertApartment(String suffix, int floor, String area) {
        String code = prefix + suffix;
        jdbc.update("insert into apartments (code,floor,area,created_at,updated_at) values (?,?,?,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",
                code, floor, new BigDecimal(area));
        return jdbc.queryForObject("select id from apartments where code=?", Long.class, code);
    }

    private Long createUnassignedResidentAccount(String suffix) throws Exception {
        // Legacy-data fixture only: the direct management API now rejects resident creation.
        jdbc.update("insert into users(username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values(?,?,?,'RESIDENT',true,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",
                prefix + suffix, encoder.encode("Resident-Test-Only-2026"), "Cư dân " + suffix);
        return jdbc.queryForObject("select id from users where username=?", Long.class, prefix + suffix);
    }

    private MockHttpSession login(String username, String password) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession();
        var csrf = mapper.readTree(result.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session)
                        .header(csrf.get("headerName").asText(), csrf.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk());
        return session;
    }

    private ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        var csrf = mapper.readTree(result.getResponse().getContentAsString());
        return mvc.perform(request.session(session)
                .header(csrf.get("headerName").asText(), csrf.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)));
    }

    private static final java.util.concurrent.atomic.AtomicLong IDENTITY_SEQ =
            new java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis() % 8_000_000_000L);

    private String nextIdentity() {
        return String.format("07%010d", IDENTITY_SEQ.incrementAndGet() % 10_000_000_000L);
    }

    private Map<String, Object> householdPayload(Long apartmentId, String repName, String phone, String identityNumber) {
        return householdPayload(apartmentId, repName, phone, identityNumber,
                prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
    }

    private Map<String, Object> householdPayload(
            Long apartmentId,
            String repName,
            String phone,
            String identityNumber,
            String username) {
        Map<String, Object> rep = new HashMap<>();
        rep.put("fullName", repName);
        rep.put("birthDate", "1990-04-15");
        rep.put("gender", "MALE");
        if (phone != null) rep.put("phone", phone);
        rep.put("identityNumber", identityNumber != null ? identityNumber : nextIdentity());

        Map<String, Object> body = new HashMap<>();
        body.put("apartmentId", apartmentId);
        body.put("moveInDate", "2026-11-01");
        body.put("note", "Hộ mẫu Phase 7");
        body.put("representative", rep);
        body.put("account", Map.of("username", username, "password", "Resident-Test-2026", "email", "head@example.test"));
        return body;
    }

    @Test
    void requiresExplicitMoveInDateWithoutCreatingPartialIntakeOrClearingExistingDate() throws Exception {
        Long aptId = insertApartment("DATES", 1, "60.00");
        var body = householdPayload(aptId, "Chủ hộ ngày đến", null, null);
        String username = ((Map<?, ?>) body.get("account")).get("username").toString();
        for (String endpoint : List.of("/api/households", "/api/household-intake")) {
            for (boolean explicitNull : List.of(false, true)) {
                if (explicitNull) body.put("moveInDate", null);
                else body.remove("moveInDate");
                write(admin, post(endpoint), body)
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.fieldErrors.moveInDate").exists());
            }
        }
        assertThat(jdbc.queryForObject("select count(*) from users where username=?", Integer.class, username)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from households where apartment_id=?", Integer.class, aptId)).isZero();

        body.put("moveInDate", "2026-11-01");
        var created = write(staff, post("/api/household-intake"), body)
                .andExpect(status().isCreated()).andReturn();
        Long householdId = mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        var update = new HashMap<String, Object>();
        update.put("note", "Không được ghi khi thiếu ngày");
        for (boolean explicitNull : List.of(false, true)) {
            if (explicitNull) update.put("moveInDate", null);
            write(admin, put("/api/households/" + householdId), update)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.moveInDate").exists());
        }
        mvc.perform(get("/api/households/" + householdId).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moveInDate").value("2026-11-01"))
                .andExpect(jsonPath("$.note").value("Hộ mẫu Phase 7"));
    }

    @Test
    void createsHouseholdWithMembersAndSyncsApartmentResidentAndEventLists() throws Exception {
        Long aptId = insertApartment("A101", 1, "70.25");
        String aptCode = prefix + "A101";

        mvc.perform(get("/api/households/apartment-candidates").session(admin).param("q", aptCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(aptId.toString()));

        String natId1 = nextIdentity();
        var createRes = write(admin, post("/api/households"), householdPayload(aptId, "Nguyễn Văn An", "0901234567", natId1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.code").doesNotExist())
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.moveInDate").value("2026-11-01"))
                .andExpect(jsonPath("$.moveOutDate").isEmpty())
                .andExpect(jsonPath("$.memberCount").value(1))
                .andExpect(jsonPath("$.representative.fullName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.members.length()").value(1))
                .andReturn();
        Long hhId = mapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(get("/api/households/" + hhId + "/events").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.eventType=='MOVE_IN')].effectiveDate").value(org.hamcrest.Matchers.hasItem("2026-11-01")))
                .andExpect(jsonPath("$[?(@.eventType=='REGISTER_RESIDENCE')]").isNotEmpty());

        mvc.perform(get("/api/households/apartment-candidates").session(admin).param("q", aptCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        String natId2 = nextIdentity();
        write(admin, post("/api/residents"), Map.of(
                "householdId", hhId,
                "fullName", "Trần Thị Bình",
                "birthDate", "1992-08-20",
                "gender", "FEMALE",
                "relationship", "Vợ",
                "phone", "+84912345678",
                "identityNumber", natId2
        )).andExpect(status().isCreated())
                .andExpect(jsonPath("$.representative").value(false))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.apartmentCode").value(aptCode));

        String natId3 = nextIdentity();
        write(admin, post("/api/residents"), Map.of(
                "householdId", hhId,
                "fullName", "Nguyễn Minh Khang",
                "birthDate", "2020-05-10",
                "gender", "MALE",
                "relationship", "Con",
                "identityNumber", natId3
        )).andExpect(status().isCreated())
                .andExpect(jsonPath("$.phone").isEmpty())
                .andExpect(jsonPath("$.identityNumber").value(natId3));

        write(staff, post("/api/residents"), Map.of(
                "householdId", hhId,
                "fullName", "Nguyễn Bảo Ngọc",
                "birthDate", "2022-09-01",
                "gender", "FEMALE",
                "relationship", "Con",
                "identityNumber", nextIdentity()
        )).andExpect(status().isCreated());

        mvc.perform(get("/api/households").session(staff).param("q", aptCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].active").value(true))
                .andExpect(jsonPath("$.items[0].memberCount").value(4))
                .andExpect(jsonPath("$.items[0].representative.phone").value("0901234567"));

        mvc.perform(get("/api/households/" + hhId).session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(4))
                .andExpect(jsonPath("$.members.length()").value(4));

        mvc.perform(get("/api/apartments").session(staff).param("q", aptCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].occupied").value(true))
                .andExpect(jsonPath("$.items[0].household.active").value(true))
                .andExpect(jsonPath("$.items[0].household.memberCount").value(4));

        mvc.perform(get("/api/apartments/" + aptId).session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.occupied").value(true))
                .andExpect(jsonPath("$.occupancyStatus").value("OCCUPIED"))
                .andExpect(jsonPath("$.household.id").value(hhId.toString()))
                .andExpect(jsonPath("$.household.members.length()").value(4));

        mvc.perform(get("/api/residents").session(staff).param("householdId", hhId.toString()).param("active", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
        mvc.perform(get("/api/residents").session(staff).param("apartmentId", aptId.toString()).param("size", "2").param("page", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/api/residents").session(staff).param("q", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void rollsBackHouseholdCreationWhenFailureOccursMidTransaction() throws Exception {
        Long aptId = insertApartment("RB1", 2, "65.00");

        Map<String, Object> futureDobPayload = householdPayload(aptId, "Người Sai Ngày", null, null);
        @SuppressWarnings("unchecked")
        Map<String, Object> repMap = (Map<String, Object>) futureDobPayload.get("representative");
        repMap.put("birthDate", LocalDate.now(VIETNAM_ZONE).plusDays(5).toString());
        write(admin, post("/api/households"), futureDobPayload)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['representative.birthDate']").exists());
        assertThat(households.existsByApartmentId(aptId)).isFalse();

        SessionUser adminUser = SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        String rollbackUsername = prefix + "rollback";
        var request = new CreateHouseholdRequest(
                aptId,
                LocalDate.of(2026, 11, 1),
                "Rollback test",
                new CreateHouseholdRequest.RepresentativeInput(
                        "Người Lỗi Giữa Chừng", LocalDate.of(1990, 1, 1), Gender.MALE, null, nextIdentity(), null),
                new CreateHouseholdRequest.AccountInput(rollbackUsername, "Resident-Test-2026", null)
        );
        Mockito.doThrow(new IllegalStateException("Simulated failure after household insert"))
                .when(residents).saveAndFlush(any());
        assertThatThrownBy(() -> householdService.create(adminUser, request))
                .isInstanceOf(IllegalStateException.class);
        Mockito.reset(residents);

        assertThat(households.existsByApartmentId(aptId)).isFalse();
        assertThat(users.existsByUsername(rollbackUsername)).isFalse();
        Integer count = jdbc.queryForObject("select count(*) from households where apartment_id=?", Integer.class, aptId);
        assertThat(count).isZero();
    }

    @Test
    void preventsTwoResidingHouseholdsInSameApartmentIncludingConcurrent() throws Exception {
        Long activeAptId = insertApartment("DUP1", 3, "80.00");

        write(admin, post("/api/households"), householdPayload(activeAptId, "Chủ Thứ Nhất", "0900000001", null))
                .andExpect(status().isCreated());

        write(admin, post("/api/households"), householdPayload(activeAptId, "Chủ Thứ Hai", "0900000002", null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("HOUSEHOLD_APARTMENT_OCCUPIED"));

        Long raceAptId = insertApartment("RACE", 4, "75.00");
        SessionUser adminUser = SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            Callable<Boolean> task = () -> {
                ready.countDown();
                go.await();
                try {
                    householdService.create(adminUser, new CreateHouseholdRequest(
                            raceAptId,
                            LocalDate.of(2026, 11, 1),
                            null,
                            new CreateHouseholdRequest.RepresentativeInput(
                                    "Người Race", LocalDate.of(1990, 1, 1), Gender.OTHER, null, nextIdentity(), null),
                            new CreateHouseholdRequest.AccountInput(
                                    prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 10),
                                    "Resident-Test-2026",
                                    null)
                    ));
                    return true;
                } catch (BusinessException | DataIntegrityViolationException ex) {
                    return false;
                }
            };
            Future<Boolean> f1 = pool.submit(task);
            Future<Boolean> f2 = pool.submit(task);
            ready.await(5, TimeUnit.SECONDS);
            go.countDown();
            boolean r1 = f1.get(15, TimeUnit.SECONDS);
            boolean r2 = f2.get(15, TimeUnit.SECONDS);
            assertThat(r1 ^ r2).isTrue();
            Integer rowCount = jdbc.queryForObject("select count(*) from households where apartment_id=?", Integer.class, raceAptId);
            assertThat(rowCount).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void changesRepresentativeAtomicallyForStayingAndDepartingHeadAndRecordsEvents() throws Exception {
        Long apt1 = insertApartment("REP1", 5, "72.00");
        Long apt2 = insertApartment("REP2", 5, "72.00");

        String oldUsername = prefix + "oldhead";
        var hh1Res = write(admin, post("/api/households"), householdPayload(apt1, "Đại Diện Cũ", "0901111111", null, oldUsername))
                .andExpect(status().isCreated()).andReturn();
        var hh1Json = mapper.readTree(hh1Res.getResponse().getContentAsString());
        Long hh1Id = hh1Json.get("id").asLong();
        Long oldRepId = hh1Json.get("representative").get("id").asLong();
        MockHttpSession oldHeadSession = login(oldUsername, "Resident-Test-2026");

        var member2Res = write(admin, post("/api/residents"), Map.of(
                "householdId", hh1Id,
                "fullName", "Thành Viên Mới",
                "birthDate", "1995-03-10",
                "gender", "FEMALE",
                "relationship", "Con",
                "phone", "0905555555",
                "identityNumber", nextIdentity()
        )).andExpect(status().isCreated()).andReturn();
        Long member2Id = mapper.readTree(member2Res.getResponse().getContentAsString()).get("id").asLong();

        var member3Res = write(admin, post("/api/residents"), Map.of(
                "householdId", hh1Id,
                "fullName", "Thành Viên Thứ Ba",
                "birthDate", "1998-07-12",
                "gender", "MALE",
                "relationship", "Con",
                "identityNumber", nextIdentity()
        )).andExpect(status().isCreated()).andReturn();
        Long member3Id = mapper.readTree(member3Res.getResponse().getContentAsString()).get("id").asLong();

        var hh2Res = write(admin, post("/api/households"), householdPayload(apt2, "Người Hộ Khác", "0902222222", null))
                .andExpect(status().isCreated()).andReturn();
        Long outsiderId = mapper.readTree(hh2Res.getResponse().getContentAsString()).get("representative").get("id").asLong();

        Map<String, Object> validAccount = Map.of("username", prefix + "head2", "password", "Resident-Test-2026");

        // Reject outsider
        write(admin, put("/api/households/" + hh1Id + "/representative"), Map.of(
                "residentId", outsiderId, "account", validAccount, "previousHeadMoveOut", false,
                "previousHeadRelationship", "Cha", "effectiveDate", "2026-11-10", "reason", "Test outsider"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("REPRESENTATIVE_NOT_IN_HOUSEHOLD"));

        // Reject missing resident
        write(admin, put("/api/households/" + hh1Id + "/representative"), Map.of(
                "residentId", 999999999L, "account", validAccount, "previousHeadMoveOut", false,
                "previousHeadRelationship", "Cha", "effectiveDate", "2026-11-10", "reason", "Test missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESIDENT_NOT_FOUND"));

        // Reject promoting current HEAD
        write(admin, put("/api/households/" + hh1Id + "/representative"), Map.of(
                "residentId", oldRepId, "account", validAccount, "previousHeadMoveOut", false,
                "previousHeadRelationship", "Cha", "effectiveDate", "2026-11-10", "reason", "Test same"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SAME_REPRESENTATIVE"));

        // Reject keeping HEAD as previousHeadRelationship when staying
        write(admin, put("/api/households/" + hh1Id + "/representative"), Map.of(
                "residentId", member2Id, "account", validAccount, "previousHeadMoveOut", false,
                "previousHeadRelationship", "HEAD", "effectiveDate", "2026-11-10", "reason", "Test dual head"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("MULTIPLE_HEAD_NOT_ALLOWED"));

        // Reject future effectiveDate or before moveInDate
        write(admin, put("/api/households/" + hh1Id + "/representative"), Map.of(
                "residentId", member2Id, "account", validAccount, "previousHeadMoveOut", false,
                "previousHeadRelationship", "Cha", "effectiveDate", LocalDate.now(VIETNAM_ZONE).plusDays(2).toString(), "reason", "Future"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.effectiveDate").exists());
        write(admin, put("/api/households/" + hh1Id + "/representative"), Map.of(
                "residentId", member2Id, "account", validAccount, "previousHeadMoveOut", false,
                "previousHeadRelationship", "Cha", "effectiveDate", "2026-10-01", "reason", "Before move-in"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.effectiveDate").exists());

        // DB uk_residents_active_head blocks having two active HEADs directly
        assertThatThrownBy(() -> jdbc.update("update residents set relationship='HEAD' where id=?", member2Id))
                .isInstanceOf(DataIntegrityViolationException.class);

        // 1. Valid change where previous HEAD stays as "Cha"
        write(staff, put("/api/households/" + hh1Id + "/representative"), Map.of(
                "residentId", member2Id,
                "account", validAccount,
                "previousHeadMoveOut", false,
                "previousHeadRelationship", "Cha",
                "effectiveDate", "2026-11-10",
                "reason", "Chuyển quyền chủ hộ cho con"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(hh1Id.toString()))
                .andExpect(jsonPath("$.representative.id").value(member2Id.toString()))
                .andExpect(jsonPath("$.representative.fullName").value("Thành Viên Mới"))
                .andExpect(jsonPath("$.memberCount").value(3));

        // Old session & account revoked immediately; new account can log in
        mvc.perform(get("/api/auth/me").session(oldHeadSession)).andExpect(status().isUnauthorized());
        MockHttpSession secondHeadSession = login(prefix + "head2", "Resident-Test-2026");
        mvc.perform(get("/api/households/me").session(secondHeadSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.representative.id").value(member2Id.toString()));

        mvc.perform(get("/api/residents/" + oldRepId).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.representative").value(false))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.relationship").value("Cha"));
        mvc.perform(get("/api/residents/" + member2Id).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.representative").value(true))
                .andExpect(jsonPath("$.relationship").value("HEAD"));

        // 2. Valid change where previous HEAD moves out / passes away in the same atomic transaction
        write(admin, put("/api/households/" + hh1Id + "/representative"), Map.of(
                "residentId", member3Id,
                "account", Map.of("username", prefix + "head3", "password", "Resident-Test-2026"),
                "previousHeadMoveOut", true,
                "effectiveDate", "2026-11-20",
                "reason", "Chủ hộ chuyển đi nơi khác"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.representative.id").value(member3Id.toString()))
                .andExpect(jsonPath("$.memberCount").value(2));

        mvc.perform(get("/api/auth/me").session(secondHeadSession)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/residents/" + member2Id).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        // Verify events recorded without password secrets (1 intake = MOVE_IN + REGISTER_RESIDENCE + 2 added members + 2 rep changes + 1 departed head move-out)
        String eventsJson = mvc.perform(get("/api/households/" + hh1Id + "/events").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7))
                .andReturn().getResponse().getContentAsString();
        assertThat(eventsJson).contains("CHANGE_REPRESENTATIVE", "MOVE_OUT", "MOVE_IN");
        assertThat(eventsJson).doesNotContain("Resident-Test-2026", "password");
    }

    @Test
    void movesOutIndividualMemberWithoutDeletingAndEnforcesV16IdentityUniqueness() throws Exception {
        Long apt1 = insertApartment("MO1", 2, "65.00");
        Long apt2 = insertApartment("MO2", 2, "70.00");
        String sharedIdentity = nextIdentity();

        var hh1Res = write(admin, post("/api/households"), householdPayload(apt1, "Chủ Hộ Một", "0901111111", null))
                .andExpect(status().isCreated()).andReturn();
        var hh1Json = mapper.readTree(hh1Res.getResponse().getContentAsString());
        Long hh1Id = hh1Json.get("id").asLong();
        Long head1Id = hh1Json.get("representative").get("id").asLong();

        var hh2Res = write(admin, post("/api/households"), householdPayload(apt2, "Chủ Hộ Hai", "0902222222", null))
                .andExpect(status().isCreated()).andReturn();
        Long hh2Id = mapper.readTree(hh2Res.getResponse().getContentAsString()).get("id").asLong();

        var memberRes = write(admin, post("/api/residents"), Map.of(
                "householdId", hh1Id,
                "fullName", "Thành Viên Chuyển Đi",
                "birthDate", "1996-05-05",
                "gender", "MALE",
                "relationship", "Em",
                "identityNumber", sharedIdentity
        )).andExpect(status().isCreated()).andReturn();
        Long memberId = mapper.readTree(memberRes.getResponse().getContentAsString()).get("id").asLong();

        // Duplicate active identity number in another household is rejected
        write(admin, post("/api/residents"), Map.of(
                "householdId", hh2Id,
                "fullName", "Trùng CCCD",
                "birthDate", "1996-05-05",
                "gender", "MALE",
                "relationship", "Em",
                "identityNumber", sharedIdentity
        )).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RESIDENT_IDENTITY_NUMBER_TAKEN"));

        // Reject future date, date before moveInDate, and direct HEAD move-out
        write(admin, post("/api/residents/" + memberId + "/move-out"), Map.of(
                "effectiveDate", LocalDate.now(VIETNAM_ZONE).plusDays(1).toString(),
                "reason", "Chuyển đi"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.effectiveDate").exists());
        write(admin, post("/api/residents/" + memberId + "/move-out"), Map.of(
                "effectiveDate", "2026-10-01",
                "reason", "Chuyển đi"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.effectiveDate").exists());
        write(admin, post("/api/residents/" + head1Id + "/move-out"), Map.of(
                "effectiveDate", "2026-11-15",
                "reason", "Chủ hộ chuyển đi"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CANNOT_MOVE_OUT_REPRESENTATIVE"));

        // Valid member move-out (with >255 char reason to ensure resident.note doesn't fail truncation)
        String longReason = "Chuyển công tác sang thành phố khác. " + "Chi tiết ".repeat(35);
        write(staff, post("/api/residents/" + memberId + "/move-out"), Map.of(
                "effectiveDate", LocalDate.now(VIETNAM_ZONE).toString(),
                "reason", longReason))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.identityNumber").value(sharedIdentity));

        // Record is preserved (not deleted), household count decreased, event logged, repeat move-out rejected
        mvc.perform(get("/api/residents/" + memberId).session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/households/" + hh1Id).session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(1));
        mvc.perform(get("/api/residents/" + memberId + "/events").session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventType").value("MOVE_OUT"))
                .andExpect(jsonPath("$[0].reason").value(longReason.strip()));
        write(admin, post("/api/residents/" + memberId + "/move-out"), Map.of(
                "effectiveDate", "2026-11-16",
                "reason", "Lặp lại"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RESIDENT_ALREADY_INACTIVE"));

        // V16 enforces global identity uniqueness across all history until returning-resident re-linking is added
        write(admin, post("/api/residents"), Map.of(
                "householdId", hh2Id,
                "fullName", "Thành Viên Trùng CCCD Lịch Sử",
                "birthDate", "1996-05-05",
                "gender", "MALE",
                "relationship", "Em",
                "identityNumber", sharedIdentity
        )).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RESIDENT_IDENTITY_NUMBER_TAKEN"));

        // Registering with a distinct 12-digit identity in household 2 succeeds cleanly
        String nextMemberIdentity = nextIdentity();
        write(admin, post("/api/residents"), Map.of(
                "householdId", hh2Id,
                "fullName", "Thành Viên Hộ 2",
                "birthDate", "1996-05-05",
                "gender", "MALE",
                "relationship", "Em",
                "identityNumber", nextMemberIdentity
        )).andExpect(status().isCreated()).andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void confirmsHouseholdMoveOutReleasesApartmentAndIsolatesNewEpisode() throws Exception {
        Long aptA = insertApartment("EP1", 8, "75.00");
        Long aptOther = insertApartment("EP2", 8, "80.00");
        String returningIdentity = nextIdentity();
        String firstUser = prefix + "ep1";
        String secondUser = prefix + "ep2";

        var hh1Res = write(admin, post("/api/household-intake"), householdPayload(aptA, "Hộ Đợt 1", "0901111111", returningIdentity, firstUser))
                .andExpect(status().isCreated()).andReturn();
        Long hh1Id = mapper.readTree(hh1Res.getResponse().getContentAsString()).get("id").asLong();
        MockHttpSession session1 = login(firstUser, "Resident-Test-2026");

        write(admin, post("/api/household-intake"), householdPayload(aptOther, "Hộ Căn Khác", "0909999999", null))
                .andExpect(status().isCreated());

        // Future moveOutDate or before moveInDate must NOT release the apartment or revoke the session
        write(admin, post("/api/households/" + hh1Id + "/move-out"), Map.of(
                "moveOutDate", LocalDate.now(VIETNAM_ZONE).plusDays(3).toString(),
                "reason", "Dự kiến chuyển đi"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.moveOutDate").exists());
        write(admin, post("/api/households/" + hh1Id + "/move-out"), Map.of(
                "moveOutDate", "2026-10-01",
                "reason", "Trước ngày đến"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.moveOutDate").exists());

        mvc.perform(get("/api/apartments/" + aptA).session(admin)).andExpect(jsonPath("$.occupied").value(true));
        mvc.perform(get("/api/households/me").session(session1)).andExpect(status().isOk());

        // Confirm actual household move-out
        String moveOutDay = "2026-11-25";
        write(staff, post("/api/households/" + hh1Id + "/move-out"), Map.of(
                "moveOutDate", moveOutDay,
                "reason", "Chuyển sang nơi ở mới"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.moveOutDate").value(moveOutDay))
                .andExpect(jsonPath("$.members[0].active").value(false));

        // Repeat move-out rejected
        write(admin, post("/api/households/" + hh1Id + "/move-out"), Map.of(
                "moveOutDate", moveOutDay, "reason", "Lặp lại"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("HOUSEHOLD_MOVED_OUT"));

        // Old session revoked immediately & apartment released to VACANT
        mvc.perform(get("/api/auth/me").session(session1)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/apartments/" + aptA).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.occupied").value(false))
                .andExpect(jsonPath("$.occupancyStatus").value("VACANT"))
                .andExpect(jsonPath("$.household").doesNotExist());
        mvc.perform(get("/api/household-intake/apartment-candidates").session(staff).param("q", prefix + "EP1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        // Duplicate historical identity in a brand-new intake is rejected by V16 until re-linking exists
        var duplicateHistoryPayload = householdPayload(aptA, "Hộ Đợt 2", "0908888888", returningIdentity, secondUser);
        duplicateHistoryPayload.put("moveInDate", "2026-11-28");
        write(staff, post("/api/household-intake"), duplicateHistoryPayload)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RESIDENT_IDENTITY_NUMBER_TAKEN"));

        // New residency episode on the same apartment with a distinct identity succeeds cleanly
        var hh2Payload = householdPayload(aptA, "Hộ Đợt 2", "0908888888", nextIdentity(), secondUser);
        hh2Payload.put("moveInDate", "2026-11-28");
        var hh2Res = write(staff, post("/api/household-intake"), hh2Payload)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.moveInDate").value("2026-11-28"))
                .andReturn();
        Long hh2Id = mapper.readTree(hh2Res.getResponse().getContentAsString()).get("id").asLong();
        assertThat(hh2Id).isNotEqualTo(hh1Id);

        // History preserves both episodes in order
        mvc.perform(get("/api/apartments/" + aptA + "/residence-history").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(hh2Id.toString()))
                .andExpect(jsonPath("$[0].current").value(true))
                .andExpect(jsonPath("$[1].id").value(hh1Id.toString()))
                .andExpect(jsonPath("$[1].current").value(false))
                .andExpect(jsonPath("$[1].moveOutDate").value(moveOutDay));

        mvc.perform(get("/api/apartments/" + aptA + "/events").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5));

        // P07.12: New resident portal sees ONLY own episode & apartment, completely isolated from episode 1 & aptOther
        MockHttpSession session2 = login(secondUser, "Resident-Test-2026");
        mvc.perform(get("/api/households/me").session(session2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(hh2Id.toString()))
                .andExpect(jsonPath("$.representative.fullName").value("Hộ Đợt 2"))
                .andExpect(jsonPath("$.members.length()").value(1));
        mvc.perform(get("/api/household-contacts/household").session(session2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(hh2Id.toString()));
        mvc.perform(get("/api/apartments").session(session2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(aptA.toString()))
                .andExpect(jsonPath("$.items[0].household.id").value(hh2Id.toString()));
        mvc.perform(get("/api/apartments/" + aptA).session(session2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.household.id").value(hh2Id.toString()));
        mvc.perform(get("/api/apartments/" + aptOther).session(session2)).andExpect(status().isForbidden());
        mvc.perform(get("/api/households/" + hh1Id).session(session2)).andExpect(status().isForbidden());
        mvc.perform(get("/api/households/" + hh2Id).session(session2)).andExpect(status().isForbidden());

        // Unassigned resident sees 404 on own household portal and empty apartments list
        createUnassignedResidentAccount("NOHH");
        MockHttpSession noHouseholdSession = login(prefix + "NOHH", "Resident-Test-Only-2026");
        mvc.perform(get("/api/households/me").session(noHouseholdSession)).andExpect(status().isNotFound());
        mvc.perform(get("/api/household-contacts/household").session(noHouseholdSession)).andExpect(status().isNotFound());
        mvc.perform(get("/api/apartments").session(noHouseholdSession)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/apartments/" + aptA).session(noHouseholdSession)).andExpect(status().isForbidden());
    }

    @Test
    void cannotChangeApartmentOrHouseholdViaNormalUpdateEndpoints() throws Exception {
        Long apt1 = insertApartment("UPD1", 6, "70.00");
        Long apt2 = insertApartment("UPD2", 6, "75.00");

        var hhRes = write(admin, post("/api/households"), householdPayload(apt1, "Trần Văn A", "0903333333", null))
                .andExpect(status().isCreated()).andReturn();
        var hhJson = mapper.readTree(hhRes.getResponse().getContentAsString());
        Long hhId = hhJson.get("id").asLong();
        Long repId = hhJson.get("representative").get("id").asLong();

        var hh2Res = write(admin, post("/api/households"), householdPayload(apt2, "Lê Văn B", "0904444444", null))
                .andExpect(status().isCreated()).andReturn();
        Long hh2Id = mapper.readTree(hh2Res.getResponse().getContentAsString()).get("id").asLong();

        for (String forbiddenField : List.of("apartmentId", "code", "status", "representativeResidentId", "moveOutDate", "id")) {
            Map<String, Object> badBody = new HashMap<>();
            badBody.put("moveInDate", "2026-11-10");
            badBody.put("note", "Ghi chú mới");
            badBody.put(forbiddenField, 1);
            write(admin, put("/api/households/" + hhId), badBody)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }

        write(staff, put("/api/households/" + hhId), Map.of("moveInDate", "2026-11-15", "note", "Đã cập nhật ghi chú"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moveInDate").value("2026-11-15"))
                .andExpect(jsonPath("$.note").value("Đã cập nhật ghi chú"))
                .andExpect(jsonPath("$.apartment.id").value(apt1.toString()));

        write(admin, put("/api/residents/" + repId), Map.of(
                "householdId", hh2Id,
                "fullName", "Trần Văn A",
                "birthDate", "1990-04-15",
                "gender", "MALE",
                "relationship", "HEAD",
                "identityNumber", nextIdentity()
        )).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        String updatedIdentity = nextIdentity();
        write(staff, put("/api/residents/" + repId), Map.of(
                "fullName", "Trần Văn A Đã Sửa",
                "birthDate", "1990-04-15",
                "gender", "MALE",
                "relationship", "HEAD",
                "phone", "",
                "identityNumber", updatedIdentity
        )).andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Trần Văn A Đã Sửa"))
                .andExpect(jsonPath("$.householdId").value(hhId.toString()))
                .andExpect(jsonPath("$.phone").isEmpty())
                .andExpect(jsonPath("$.identityNumber").value(updatedIdentity));

        write(staff, put("/api/residents/" + repId), Map.of(
                "fullName", "Trần Văn A",
                "birthDate", "1990-04-15",
                "gender", "MALE",
                "relationship", "HEAD",
                "phone", "",
                "identityNumber", ""
        )).andExpect(status().isBadRequest());
    }

    @Test
    void enforcesAdminStaffAndResidentPermissionsAndRevocation() throws Exception {
        Long unassignedId = createUnassignedResidentAccount("permRes");
        Long aptAId = insertApartment("PA", 7, "70.00");
        Long aptBId = insertApartment("PB", 7, "70.00");

        var hhARes = write(admin, post("/api/households"), householdPayload(aptAId, "Chủ Hộ A", null, null))
                .andExpect(status().isCreated()).andReturn();
        var hhAJson = mapper.readTree(hhARes.getResponse().getContentAsString());
        Long hhAId = hhAJson.get("id").asLong();
        Long repAId = hhAJson.get("representative").get("id").asLong();

        var hhBRes = write(staff, post("/api/household-intake"), householdPayload(aptBId, "Chủ Hộ B", null, null))
                .andExpect(status().isCreated()).andReturn();
        var hhBJson = mapper.readTree(hhBRes.getResponse().getContentAsString());
        Long hhBId = hhBJson.get("id").asLong();
        Long repBId = hhBJson.get("representative").get("id").asLong();

        MockHttpSession residentSession = login(prefix + "permRes", "Resident-Test-Only-2026");

        // STAFF: full management read and write on households, residents, and apartment candidates
        mvc.perform(get("/api/households").session(staff).param("q", prefix)).andExpect(status().isOk());
        mvc.perform(get("/api/households/" + hhAId).session(staff)).andExpect(status().isOk());
        mvc.perform(get("/api/households/" + hhAId + "/events").session(staff)).andExpect(status().isOk());
        mvc.perform(get("/api/residents").session(staff).param("q", prefix)).andExpect(status().isOk());
        mvc.perform(get("/api/residents/" + repAId).session(staff)).andExpect(status().isOk());
        mvc.perform(get("/api/residents/" + repAId + "/events").session(staff)).andExpect(status().isOk());
        mvc.perform(get("/api/households/apartment-candidates").session(staff)).andExpect(status().isOk());
        mvc.perform(get("/api/household-intake/apartment-candidates").session(staff)).andExpect(status().isOk());

        // RESIDENT cannot access management endpoints
        mvc.perform(get("/api/households").session(residentSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/households/" + hhAId).session(residentSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/households/" + hhBId).session(residentSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/households/" + hhAId + "/events").session(residentSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/residents").session(residentSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/residents/" + repAId).session(residentSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/residents/" + repBId).session(residentSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/residents/" + repAId + "/events").session(residentSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/apartments/" + aptAId + "/events").session(residentSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/households/apartment-candidates").session(residentSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/household-intake/apartment-candidates").session(residentSession)).andExpect(status().isForbidden());
        write(residentSession, post("/api/households"), householdPayload(aptAId, "Blocked", null, null)).andExpect(status().isForbidden());
        write(residentSession, post("/api/household-intake"), householdPayload(aptAId, "Blocked", null, null)).andExpect(status().isForbidden());
        write(residentSession, put("/api/households/" + hhAId), Map.of("moveInDate", "2026-11-01")).andExpect(status().isForbidden());
        write(residentSession, post("/api/households/" + hhAId + "/move-out"), Map.of("moveOutDate", "2026-11-10", "reason", "x")).andExpect(status().isForbidden());
        write(residentSession, post("/api/residents"), Map.of("householdId", hhAId, "fullName", "X", "birthDate", "2010-01-01", "gender", "MALE", "relationship", "Con", "identityNumber", nextIdentity())).andExpect(status().isForbidden());
        write(residentSession, put("/api/residents/" + repAId), Map.of("fullName", "X", "birthDate", "1990-01-01", "gender", "MALE", "relationship", "HEAD", "identityNumber", nextIdentity())).andExpect(status().isForbidden());
        write(residentSession, post("/api/residents/" + repAId + "/move-out"), Map.of("effectiveDate", "2026-11-10", "reason", "x")).andExpect(status().isForbidden());

        // Anonymous -> 401; DELETE by ADMIN -> 405
        mvc.perform(get("/api/households")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/households/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/residents")).andExpect(status().isUnauthorized());
        write(admin, delete("/api/households/" + hhAId), Map.of()).andExpect(status().isMethodNotAllowed());
        write(admin, delete("/api/residents/" + repAId), Map.of()).andExpect(status().isMethodNotAllowed());

        // Locking unassigned resident account revokes session immediately
        write(admin, patch("/api/users/" + unassignedId + "/status"), Map.of("active", false)).andExpect(status().isOk());
        mvc.perform(get("/api/households").session(residentSession)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/residents").session(residentSession)).andExpect(status().isUnauthorized());
    }
}
