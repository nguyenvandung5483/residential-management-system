package com.bluemoon;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.dto.CreateHouseholdRequest;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.household.service.HouseholdService;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.resident.entity.ResidentStatus;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class HouseholdResidentIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired HouseholdRepository households;
    @Autowired HouseholdService householdService;
    @Autowired UserRepository users;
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
        jdbc.update("update households h join apartments a on h.apartment_id = a.id set h.representative_resident_id = null where left(a.code, ?) = ?",
                prefix.length(), prefix);
        jdbc.update("update households set representative_resident_id = null where left(code, ?) = ?",
                prefix.length(), prefix);
        jdbc.update("delete r from residents r join households h on r.household_id = h.id join apartments a on h.apartment_id = a.id where left(a.code, ?) = ?",
                prefix.length(), prefix);
        jdbc.update("delete r from residents r join households h on r.household_id = h.id where left(h.code, ?) = ?",
                prefix.length(), prefix);
        jdbc.update("delete h from households h join apartments a on h.apartment_id = a.id where left(a.code, ?) = ?",
                prefix.length(), prefix);
        jdbc.update("delete from households where left(code, ?) = ?", prefix.length(), prefix);
        jdbc.update("delete from apartments where left(code, ?) = ?", prefix.length(), prefix);
        jdbc.update("delete from users where left(username, ?) = ?", prefix.length(), prefix);
    }

    private Long insertApartment(String suffix, int floor, String area) {
        String code = prefix + suffix;
        jdbc.update("insert into apartments (code,floor,area,created_at,updated_at) values (?,?,?,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",
                code, floor, new BigDecimal(area));
        return jdbc.queryForObject("select id from apartments where code=?", Long.class, code);
    }

    private Long createOwner(String suffix) throws Exception {
        var res = write(admin, post("/api/users"), Map.of(
                "username", prefix + suffix,
                "password", "Owner-Test-Only-2026",
                "fullName", "Chủ hộ " + suffix,
                "role", "RESIDENT"
        )).andExpect(status().isCreated()).andReturn();
        return mapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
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

    private Map<String, Object> householdPayload(String codeSuffix, Long apartmentId, String repName, String phone, String nationalId) {
        Map<String, Object> rep = new HashMap<>();
        rep.put("fullName", repName);
        rep.put("dateOfBirth", "1990-04-15");
        rep.put("gender", "MALE");
        if (phone != null) rep.put("phone", phone);
        if (nationalId != null) rep.put("nationalId", nationalId);
        rep.put("status", "RESIDING");

        Map<String, Object> body = new HashMap<>();
        if (codeSuffix != null) body.put("code", prefix + codeSuffix);
        body.put("apartmentId", apartmentId);
        body.put("moveInDate", "2026-11-01");
        body.put("note", "Hộ mẫu Phase 7");
        body.put("representative", rep);
        body.put("account", Map.of("username", prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12), "password", "Resident-Test-2026", "email", "head@example.test"));
        return body;
    }

    @Test
    void requiresExplicitMoveInDateWithoutCreatingPartialIntakeOrClearingExistingDate() throws Exception {
        Long aptId = insertApartment("DATES", 1, "60.00");
        var body = householdPayload("DATES", aptId, "Chủ hộ ngày đến", null, null);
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
    void createsHouseholdWithThreeMembersAndSyncsApartmentAndResidentLists() throws Exception {
        Long aptId = insertApartment("A101", 1, "70.25");

        // Verify vacant apartment appears in candidates
        mvc.perform(get("/api/households/apartment-candidates").session(admin).param("q", prefix + "A101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(aptId.toString()));

        // Create household with representative (auto-generated code if omitted)
        String natId1 = prefix.substring(0, 8) + "0001";
        var createRes = write(admin, post("/api/households"), householdPayload(null, aptId, "Nguyễn Văn An", "0901234567", natId1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.matchesPattern("HG-[0-9]{6,}")))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.moveInDate").value("2026-11-01"))
                .andExpect(jsonPath("$.memberCount").value(1))
                .andExpect(jsonPath("$.representative.fullName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.members.length()").value(1))
                .andReturn();
        var hhJson = mapper.readTree(createRes.getResponse().getContentAsString());
        Long hhId = hhJson.get("id").asLong();
        String hhCode = hhJson.get("code").asText();

        // Apartment no longer in vacant candidates
        mvc.perform(get("/api/households/apartment-candidates").session(admin).param("q", prefix + "A101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Add spouse (with phone & CCCD)
        String natId2 = prefix.substring(0, 8) + "0002";
        write(admin, post("/api/residents"), Map.of(
                "householdId", hhId,
                "fullName", "Trần Thị Bình",
                "dateOfBirth", "1992-08-20",
                "gender", "FEMALE",
                "relationship", "Vợ",
                "phone", "+84912345678",
                "nationalId", natId2,
                "status", "RESIDING"
        )).andExpect(status().isCreated())
                .andExpect(jsonPath("$.representative").value(false))
                .andExpect(jsonPath("$.householdCode").value(hhCode))
                .andExpect(jsonPath("$.apartmentCode").value(prefix + "A101"));

        // Add child (NO phone, NO nationalId — allowed!)
        write(admin, post("/api/residents"), Map.of(
                "householdId", hhId,
                "fullName", "Nguyễn Minh Khang",
                "dateOfBirth", "2020-05-10",
                "gender", "MALE",
                "relationship", "Con",
                "status", "RESIDING"
        )).andExpect(status().isCreated())
                .andExpect(jsonPath("$.phone").isEmpty())
                .andExpect(jsonPath("$.nationalId").isEmpty());

        // Add second child also with null nationalId (multiple NULLs allowed by unique constraint)
        write(admin, post("/api/residents"), Map.of(
                "householdId", hhId,
                "fullName", "Nguyễn Bảo Ngọc",
                "dateOfBirth", "2022-09-01",
                "gender", "FEMALE",
                "relationship", "Con",
                "status", "TEMPORARY_ABSENT"
        )).andExpect(status().isCreated());

        // Household list & detail show 4 current members (including TEMPORARY_ABSENT)
        mvc.perform(get("/api/households").session(staff).param("q", hhCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].memberCount").value(4))
                .andExpect(jsonPath("$.items[0].representative.phone").value("0901234567"));

        mvc.perform(get("/api/households/" + hhId).session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(4))
                .andExpect(jsonPath("$.members.length()").value(4));

        // Apartment list & detail dynamically reflect occupied=true and members
        mvc.perform(get("/api/apartments").session(staff).param("q", prefix + "A101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].occupied").value(true))
                .andExpect(jsonPath("$.items[0].household.code").value(hhCode))
                .andExpect(jsonPath("$.items[0].household.memberCount").value(4));

        mvc.perform(get("/api/apartments/" + aptId).session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.occupied").value(true))
                .andExpect(jsonPath("$.occupancyStatus").value("OCCUPIED"))
                .andExpect(jsonPath("$.household.id").value(hhId.toString()))
                .andExpect(jsonPath("$.household.members.length()").value(4));

        // Resident list filters and wildcard escaping
        mvc.perform(get("/api/residents").session(staff).param("householdId", hhId.toString()).param("status", "TEMPORARY_ABSENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].fullName").value("Nguyễn Bảo Ngọc"));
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

        // 1. Validation error on representative leaves 0 households
        Map<String, Object> futureDobPayload = householdPayload("RBFAIL1", aptId, "Người Sai Ngày", null, null);
        @SuppressWarnings("unchecked")
        Map<String, Object> repMap = (Map<String, Object>) futureDobPayload.get("representative");
        repMap.put("dateOfBirth", LocalDate.now().plusDays(5).toString());
        write(admin, post("/api/households"), futureDobPayload)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['representative.dateOfBirth']").exists());
        assertThat(households.existsByApartmentId(aptId)).isFalse();

        // 2. Simulated runtime failure right when saving representative AFTER household insert flushed
        SessionUser adminUser = SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        var request = new CreateHouseholdRequest(
                prefix + "RBFAIL2",
                aptId,
                LocalDate.of(2026, 11, 1),
                "Rollback test",
                new CreateHouseholdRequest.RepresentativeInput("Người Lỗi Giữa Chừng", null, Gender.MALE, null, null, ResidentStatus.RESIDING, null),
                new CreateHouseholdRequest.AccountInput(prefix + "rollback", "Resident-Test-2026", null)
        );
        Mockito.doThrow(new IllegalStateException("Simulated failure after household insert"))
                .when(residents).saveAndFlush(any());
        assertThatThrownBy(() -> householdService.create(adminUser, request))
                .isInstanceOf(IllegalStateException.class);
        Mockito.reset(residents);

        // Household insert MUST be completely rolled back (no orphan household without representative)
        assertThat(households.existsByApartmentId(aptId)).isFalse();
        assertThat(households.existsByCode(prefix + "RBFAIL2")).isFalse();
        Integer count = jdbc.queryForObject("select count(*) from households where apartment_id=?", Integer.class, aptId);
        assertThat(count).isZero();
    }

    @Test
    void preventsTwoHouseholdsInSameApartmentIncludingConcurrent() throws Exception {
        Long activeAptId = insertApartment("DUP1", 3, "80.00");

        // Create first household
        write(admin, post("/api/households"), householdPayload("H_FIRST", activeAptId, "Chủ Thứ Nhất", "0900000001", null))
                .andExpect(status().isCreated());

        // Second household on same apartment rejected with 409
        write(admin, post("/api/households"), householdPayload("H_SECOND", activeAptId, "Chủ Thứ Hai", "0900000002", null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("HOUSEHOLD_APARTMENT_OCCUPIED"));

        // Concurrent creation race on a fresh vacant apartment: strictly 1 succeeds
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
                            null, raceAptId, null, null,
                            new CreateHouseholdRequest.RepresentativeInput("Người Race", null, Gender.OTHER, null, null, ResidentStatus.RESIDING, null),
                            new CreateHouseholdRequest.AccountInput(prefix + "race", "Resident-Test-2026", null)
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
    void changesRepresentativeWithinHouseholdAndRejectsInvalidCandidates() throws Exception {
        Long apt1 = insertApartment("REP1", 5, "72.00");
        Long apt2 = insertApartment("REP2", 5, "72.00");

        var hh1Res = write(admin, post("/api/households"), householdPayload("HREP1", apt1, "Đại Diện Cũ", "0901111111", null))
                .andExpect(status().isCreated()).andReturn();
        var hh1Json = mapper.readTree(hh1Res.getResponse().getContentAsString());
        Long hh1Id = hh1Json.get("id").asLong();
        Long oldRepId = hh1Json.get("representative").get("id").asLong();

        var member2Res = write(admin, post("/api/residents"), Map.of(
                "householdId", hh1Id,
                "fullName", "Thành Viên Mới",
                "relationship", "Con",
                "status", "RESIDING"
        )).andExpect(status().isCreated()).andReturn();
        Long member2Id = mapper.readTree(member2Res.getResponse().getContentAsString()).get("id").asLong();

        // Other household's resident
        var hh2Res = write(admin, post("/api/households"), householdPayload("HREP2", apt2, "Người Hộ Khác", "0902222222", null))
                .andExpect(status().isCreated()).andReturn();
        Long outsiderId = mapper.readTree(hh2Res.getResponse().getContentAsString()).get("representative").get("id").asLong();

        // Reject outsider via API
        write(admin, put("/api/households/" + hh1Id + "/representative"), Map.of("residentId", outsiderId))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("REPRESENTATIVE_NOT_IN_HOUSEHOLD"));

        // DB composite FK also rejects outsider directly
        assertThatThrownBy(() -> jdbc.update("update households set representative_resident_id=? where id=?", outsiderId, hh1Id))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Reject missing resident
        write(admin, put("/api/households/" + hh1Id + "/representative"), Map.of("residentId", 999999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESIDENT_NOT_FOUND"));

        // Valid change to member2Id
        write(admin, put("/api/households/" + hh1Id + "/representative"), Map.of("residentId", member2Id, "account", Map.of("username", prefix + "head2", "password", "Resident-Test-2026")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.representative.id").value(member2Id.toString()))
                .andExpect(jsonPath("$.representative.fullName").value("Thành Viên Mới"));

        // Verify old representative became "Thành viên" and new representative is "Chủ hộ"
        mvc.perform(get("/api/residents/" + oldRepId).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.representative").value(false))
                .andExpect(jsonPath("$.relationship").value("Thành viên"));
        mvc.perform(get("/api/residents/" + member2Id).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.representative").value(true))
                .andExpect(jsonPath("$.relationship").value("HEAD"));

        // Idempotent repeat succeeds
        write(admin, put("/api/households/" + hh1Id + "/representative"), Map.of("residentId", member2Id, "account", Map.of("username", prefix + "head2", "password", "Resident-Test-2026")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.representative.id").value(member2Id.toString()));
    }

    @Test
    void cannotChangeApartmentOrHouseholdViaNormalUpdateEndpoints() throws Exception {
        Long apt1 = insertApartment("UPD1", 6, "70.00");
        Long apt2 = insertApartment("UPD2", 6, "75.00");

        var hhRes = write(admin, post("/api/households"), householdPayload("HUPD1", apt1, "Trần Văn A", "0903333333", null))
                .andExpect(status().isCreated()).andReturn();
        var hhJson = mapper.readTree(hhRes.getResponse().getContentAsString());
        Long hhId = hhJson.get("id").asLong();
        Long repId = hhJson.get("representative").get("id").asLong();

        var hh2Res = write(admin, post("/api/households"), householdPayload("HUPD2", apt2, "Lê Văn B", "0904444444", null))
                .andExpect(status().isCreated()).andReturn();
        Long hh2Id = mapper.readTree(hh2Res.getResponse().getContentAsString()).get("id").asLong();

        // Injecting apartmentId, code, status, or representativeResidentId on PUT /api/households/{id} is rejected
        for (String forbiddenField : List.of("apartmentId", "code", "status", "representativeResidentId", "id")) {
            Map<String, Object> badBody = new HashMap<>();
            badBody.put("note", "Ghi chú mới");
            badBody.put(forbiddenField, 1);
            write(admin, put("/api/households/" + hhId), badBody)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }

        // Valid PUT /api/households/{id} updates only moveInDate and note
        write(admin, put("/api/households/" + hhId), Map.of("moveInDate", "2026-11-15", "note", "Đã cập nhật ghi chú"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moveInDate").value("2026-11-15"))
                .andExpect(jsonPath("$.note").value("Đã cập nhật ghi chú"))
                .andExpect(jsonPath("$.apartment.id").value(apt1.toString()));

        // Injecting householdId on PUT /api/residents/{id} is rejected
        write(admin, put("/api/residents/" + repId), Map.of(
                "householdId", hh2Id,
                "fullName", "Trần Văn A",
                "relationship", "Chủ hộ"
        )).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        // Valid PUT /api/residents/{id} updates profile and keeps householdId unchanged
        write(admin, put("/api/residents/" + repId), Map.of(
                "fullName", "Trần Văn A Đã Sửa",
                "relationship", "Chủ hộ",
                "phone", "",
                "nationalId", ""
        )).andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Trần Văn A Đã Sửa"))
                .andExpect(jsonPath("$.householdId").value(hhId.toString()))
                .andExpect(jsonPath("$.phone").isEmpty())
                .andExpect(jsonPath("$.nationalId").isEmpty());
    }

    @Test
    void enforcesAdminStaffAndOwnerPermissionsAndRevocation() throws Exception {
        Long ownerAId = createOwner("ownerPermA");
        Long aptAId = insertApartment("PA", 7, "70.00");
        Long aptBId = insertApartment("PB", 7, "70.00");

        var hhARes = write(admin, post("/api/households"), householdPayload("HPA", aptAId, "Chủ Hộ A", null, null))
                .andExpect(status().isCreated()).andReturn();
        var hhAJson = mapper.readTree(hhARes.getResponse().getContentAsString());
        Long hhAId = hhAJson.get("id").asLong();
        Long repAId = hhAJson.get("representative").get("id").asLong();

        var hhBRes = write(admin, post("/api/households"), householdPayload("HPB", aptBId, "Chủ Hộ B", null, null))
                .andExpect(status().isCreated()).andReturn();
        var hhBJson = mapper.readTree(hhBRes.getResponse().getContentAsString());
        Long hhBId = hhBJson.get("id").asLong();
        Long repBId = hhBJson.get("representative").get("id").asLong();

        MockHttpSession ownerA = login(prefix + "ownerPermA", "Owner-Test-Only-2026");

        // STAFF: read allowed, all writes forbidden
        mvc.perform(get("/api/households").session(staff).param("q", prefix)).andExpect(status().isOk());
        mvc.perform(get("/api/households/" + hhAId).session(staff)).andExpect(status().isOk());
        mvc.perform(get("/api/residents").session(staff).param("q", prefix)).andExpect(status().isOk());
        mvc.perform(get("/api/residents/" + repAId).session(staff)).andExpect(status().isOk());
        mvc.perform(get("/api/households/apartment-candidates").session(staff)).andExpect(status().isForbidden());
        write(staff, post("/api/households"), householdPayload("HSTAFF", aptAId, "Staff Blocked", null, null)).andExpect(status().isForbidden());
        write(staff, put("/api/households/" + hhAId), Map.of("note", "x")).andExpect(status().isForbidden());
        write(staff, put("/api/households/" + hhAId + "/representative"), Map.of("residentId", repAId)).andExpect(status().isForbidden());
        write(staff, post("/api/residents"), Map.of("householdId", hhAId, "fullName", "X", "relationship", "Con")).andExpect(status().isForbidden());
        write(staff, put("/api/residents/" + repAId), Map.of("fullName", "X", "relationship", "Chủ hộ")).andExpect(status().isForbidden());

        // Resident portal is implemented through household identity in phases 6/7.
        mvc.perform(get("/api/households").session(ownerA)).andExpect(status().isForbidden());
        mvc.perform(get("/api/households/" + hhAId).session(ownerA)).andExpect(status().isForbidden());
        mvc.perform(get("/api/households/" + hhBId).session(ownerA)).andExpect(status().isForbidden());
        mvc.perform(get("/api/residents").session(ownerA)).andExpect(status().isForbidden());
        mvc.perform(get("/api/residents/" + repAId).session(ownerA)).andExpect(status().isForbidden());
        mvc.perform(get("/api/residents/" + repBId).session(ownerA)).andExpect(status().isForbidden());

        mvc.perform(get("/api/households/apartment-candidates").session(ownerA)).andExpect(status().isForbidden());
        write(ownerA, post("/api/households"), householdPayload("HOWN", aptAId, "Owner Blocked", null, null)).andExpect(status().isForbidden());
        write(ownerA, put("/api/households/" + hhAId), Map.of("note", "x")).andExpect(status().isForbidden());
        write(ownerA, post("/api/residents"), Map.of("householdId", hhAId, "fullName", "X", "relationship", "Con")).andExpect(status().isForbidden());
        write(ownerA, put("/api/residents/" + repAId), Map.of("fullName", "X", "relationship", "Chủ hộ")).andExpect(status().isForbidden());

        // Anonymous -> 401; DELETE by ADMIN -> 405
        mvc.perform(get("/api/households")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/residents")).andExpect(status().isUnauthorized());
        write(admin, delete("/api/households/" + hhAId), Map.of()).andExpect(status().isMethodNotAllowed());
        write(admin, delete("/api/residents/" + repAId), Map.of()).andExpect(status().isMethodNotAllowed());

        // Revoking ownerA invalidates session immediately
        write(admin, patch("/api/users/" + ownerAId + "/status"), Map.of("active", false)).andExpect(status().isOk());
        mvc.perform(get("/api/households").session(ownerA)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/residents").session(ownerA)).andExpect(status().isUnauthorized());
    }
}
