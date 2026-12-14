package com.bluemoon;

import com.bluemoon.modules.apartment.dto.ApartmentRequest;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.apartment.service.*;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class ApartmentIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired ApartmentRepository apartments;
    @Autowired ApartmentService service;
    @Autowired UserRepository users;
    private String prefix;
    private MockHttpSession admin;
    private MockHttpSession staff;

    @BeforeEach
    void setup() throws Exception {
        prefix = "T6" + UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase(Locale.ROOT);
        insert("A", 1, "70.00");
        insert("B", 2, "80.50");
        admin = login("test_admin", "Admin-Test-Only-2026");
        staff = login("test_staff", "Staff-Test-Only-2026");
    }

    @AfterEach
    void cleanup() {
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

    private void insert(String suffix, int floor, String area) {
        jdbc.update("insert into apartments (code,floor,area,created_at,updated_at) values (?,?,?,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",
                prefix + suffix, floor, new BigDecimal(area));
    }

    private Long id(String suffix) {
        return jdbc.queryForObject("select id from apartments where code=?", Long.class, prefix + suffix);
    }

    private Map<String, Object> snapshot(String suffix) {
        return jdbc.queryForMap("select * from apartments where code=?", prefix + suffix);
    }

    private Long createActiveHouseholdWithResidentAccount(String suffix, Long apartmentId, boolean active) {
        String username = prefix + "_RES_" + suffix;
        jdbc.update("insert into users (username,password_hash,full_name,role,active,auth_version,created_at,updated_at) "
                + "values (?,?,'Resident User','RESIDENT',true,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",
                username, encoder.encode("Resident-Test-Only-2026"));
        Long userId = jdbc.queryForObject("select id from users where username=?", Long.class, username);
        String moveInDate = active ? "2026-11-01" : "2025-01-10";
        String moveOutDate = active ? null : "2025-12-01";
        jdbc.update("insert into households (apartment_id,user_id,move_in_date,move_out_date,created_at,updated_at) "
                + "values (?,?,?,?,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",
                apartmentId, userId, moveInDate, moveOutDate);
        Long hhId = jdbc.queryForObject("select id from households where user_id=?", Long.class, userId);
        String identityNumber = String.valueOf(java.util.concurrent.ThreadLocalRandom.current().nextLong(100_000_000_000L, 999_999_999_999L));
        jdbc.update("insert into residents (household_id,full_name,birth_date,gender,relationship,phone,identity_number,active,created_at,updated_at) "
                + "values (?,?,'1990-01-01','MALE','HEAD','0901112233',?,?,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",
                hhId, "Chủ hộ " + suffix, identityNumber, active);
        return userId;
    }

    private MockHttpSession login(String username, String password) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession();
        var csrf = mapper.readTree(result.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session).header(csrf.get("headerName").asText(), csrf.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk());
        return session;
    }

    private ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        var csrf = mapper.readTree(result.getResponse().getContentAsString());
        return mvc.perform(request.session(session).header(csrf.get("headerName").asText(), csrf.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)));
    }

    private Map<String, Object> body(String suffix) {
        return new HashMap<>(Map.of("code", prefix + suffix, "floor", 3, "area", "70.25"));
    }

    @Test
    void managementStatisticsAndHistoryUseRealHouseholdsAndExcludeResidentAccess() throws Exception {
        var baseline = mapper.readTree(mvc.perform(get("/api/apartments/statistics").session(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        createActiveHouseholdWithResidentAccount("HISTORY", id("A"), false);
        Long oldHousehold = jdbc.queryForObject("select id from households where apartment_id=?", Long.class, id("A"));
        createActiveHouseholdWithResidentAccount("CURRENT", id("B"), true);
        for (var session : List.of(admin, staff)) {
            mvc.perform(get("/api/apartments/statistics").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.total").value(baseline.get("total").asInt()))
                    .andExpect(jsonPath("$.occupied").value(baseline.get("occupied").asInt() + 1))
                    .andExpect(jsonPath("$.vacant").value(baseline.get("vacant").asInt() - 1));
            mvc.perform(get("/api/apartments/" + id("A") + "/residence-history").session(session))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].id").value(oldHousehold.toString()))
                    .andExpect(jsonPath("$[0].headName").value("Chủ hộ HISTORY"))
                    .andExpect(jsonPath("$[0].moveInDate").value("2025-01-10"))
                    .andExpect(jsonPath("$[0].moveOutDate").value("2025-12-01"))
                    .andExpect(jsonPath("$[0].current").value(false));
            mvc.perform(get("/api/apartments/" + id("B") + "/residence-history").session(session))
                    .andExpect(status().isOk()).andExpect(jsonPath("$[0].current").value(true));
            mvc.perform(get("/api/apartments/999999999/residence-history").session(session)).andExpect(status().isNotFound());
        }
        var resident = login(prefix + "_RES_CURRENT", "Resident-Test-Only-2026");
        mvc.perform(get("/api/apartments/statistics").session(resident)).andExpect(status().isForbidden());
        mvc.perform(get("/api/apartments/" + id("B") + "/residence-history").session(resident)).andExpect(status().isForbidden());
        mvc.perform(get("/api/apartments/" + id("A") + "/residence-history").session(resident)).andExpect(status().isForbidden());
    }

    @Test
    void adminAndStaffListFilterAndReadDetailsWithStringIdAndOccupancy() throws Exception {
        createActiveHouseholdWithResidentAccount("OCC", id("A"), true);

        for (var session : List.of(admin, staff)) {
            mvc.perform(get("/api/apartments").session(session).param("q", prefix).param("size", "1"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.totalPages").value(2))
                    .andExpect(jsonPath("$.items[0].code").value(prefix + "A")).andExpect(jsonPath("$.items[0].id").isString())
                    .andExpect(jsonPath("$.items[0].occupied").value(true))
                    .andExpect(jsonPath("$.items[0].occupancyStatus").value("OCCUPIED"))
                    .andExpect(jsonPath("$.items[0].household.representative.fullName").value("Chủ hộ OCC"));

            mvc.perform(get("/api/apartments").session(session).param("q", prefix).param("size", "1").param("page", "1"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].code").value(prefix + "B"))
                    .andExpect(jsonPath("$.items[0].occupied").value(false))
                    .andExpect(jsonPath("$.items[0].occupancyStatus").value("VACANT"))
                    .andExpect(jsonPath("$.items[0].household").doesNotExist());

            mvc.perform(get("/api/apartments").session(session).param("q", prefix.toLowerCase(Locale.ROOT)).param("floor", "2").param("occupancy", "VACANT"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].area").value("80.50"));

            mvc.perform(get("/api/apartments").session(session).param("q", prefix).param("occupancy", "OCCUPIED"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].code").value(prefix + "A"));

            mvc.perform(get("/api/apartments/" + id("A")).session(session)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.area").value("70.00")).andExpect(jsonPath("$.id").isString())
                    .andExpect(jsonPath("$.occupied").value(true))
                    .andExpect(jsonPath("$.household.representative.fullName").value("Chủ hộ OCC"))
                    .andExpect(jsonPath("$.status").doesNotExist())
                    .andExpect(jsonPath("$.payerName").doesNotExist())
                    .andExpect(jsonPath("$.owner").doesNotExist());
        }
    }

    @Test
    void inactiveHouseholdLeavesApartmentVacantWithoutLeakingOldRepresentative() throws Exception {
        createActiveHouseholdWithResidentAccount("OLD", id("B"), false);

        mvc.perform(get("/api/apartments").session(staff).param("q", prefix + "B").param("occupancy", "VACANT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].occupied").value(false))
                .andExpect(jsonPath("$.items[0].occupancyStatus").value("VACANT"))
                .andExpect(jsonPath("$.items[0].household").doesNotExist());

        mvc.perform(get("/api/apartments/" + id("B")).session(staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.occupied").value(false))
                .andExpect(jsonPath("$.occupancyStatus").value("VACANT"))
                .andExpect(jsonPath("$.household").doesNotExist());
    }

    @Test
    void searchEscapesWildcardsAndPaginationSortsNumerically() throws Exception {
        mvc.perform(get("/api/apartments").session(admin).param("q", "%"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/apartments").session(admin).param("q", prefix).param("sort", "area,desc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].code").value(prefix + "B"));
        mvc.perform(get("/api/apartments").session(admin).param("q", prefix).param("page", "99"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0)).andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void adminAndStaffCanCreateAndUpdateManualCodeAndAreaWithDuplicateRejection() throws Exception {
        var createdByAdmin = write(admin, post("/api/apartments"), Map.of("code", "  " + prefix.toLowerCase(Locale.ROOT) + "c303 ", "floor", 30, "area", "95.5"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(prefix + "C303"))
                .andExpect(jsonPath("$.floor").value(30))
                .andExpect(jsonPath("$.area").value("95.50"))
                .andExpect(jsonPath("$.occupancyStatus").value("VACANT"))
                .andReturn();
        String c303Id = mapper.readTree(createdByAdmin.getResponse().getContentAsString()).get("id").asText();

        write(staff, post("/api/apartments"), Map.of("code", prefix + "d404", "floor", 12, "area", "68.00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(prefix + "D404"));

        // Duplicate code rejected on create (case-insensitive) and update
        write(admin, post("/api/apartments"), Map.of("code", prefix.toLowerCase(Locale.ROOT) + "c303", "floor", 5, "area", "60.00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("APARTMENT_CODE_TAKEN"))
                .andExpect(jsonPath("$.fieldErrors.code").isNotEmpty());

        write(staff, put("/api/apartments/" + c303Id), Map.of("code", prefix + "A", "floor", 10, "area", "88.00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("APARTMENT_CODE_TAKEN"));

        // Valid update by staff changes code, floor, and area cleanly
        write(staff, put("/api/apartments/" + c303Id), Map.of("code", prefix + "c303b", "floor", 29, "area", "99.75"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(prefix + "C303B"))
                .andExpect(jsonPath("$.floor").value(29))
                .andExpect(jsonPath("$.area").value("99.75"));
    }

    @Test
    void residentCanOnlyReadOwnActiveApartmentAndCannotMutateOrAccessOthers() throws Exception {
        createActiveHouseholdWithResidentAccount("RESA", id("A"), true);
        createActiveHouseholdWithResidentAccount("RESB", id("B"), true);
        insert("INACT", 3, "65.00");
        createActiveHouseholdWithResidentAccount("RES_OLD", id("INACT"), false);

        MockHttpSession residentA = login(prefix + "_RES_RESA", "Resident-Test-Only-2026");
        MockHttpSession residentOld = login(prefix + "_RES_RES_OLD", "Resident-Test-Only-2026");

        // Own list shows ONLY apt A
        mvc.perform(get("/api/apartments").session(residentA).param("q", prefix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id("A").toString()))
                .andExpect(jsonPath("$.items[0].code").value(prefix + "A"));

        // Own detail works
        mvc.perform(get("/api/apartments/" + id("A")).session(residentA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id("A").toString()))
                .andExpect(jsonPath("$.occupied").value(true));

        // Other resident's apartment and nonexistent apartment return 403
        mvc.perform(get("/api/apartments/" + id("B")).session(residentA)).andExpect(status().isForbidden());
        mvc.perform(get("/api/apartments/999999999").session(residentA)).andExpect(status().isForbidden());

        // Inactive household resident sees empty list and 403 on detail (even for previously occupied apt)
        mvc.perform(get("/api/apartments").session(residentOld))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/apartments/" + id("INACT")).session(residentOld)).andExpect(status().isForbidden());
        mvc.perform(get("/api/apartments/" + id("A")).session(residentOld)).andExpect(status().isForbidden());

        // Resident cannot create, update, or delete apartments
        write(residentA, post("/api/apartments"), body("BLOCKED")).andExpect(status().isForbidden());
        write(residentA, put("/api/apartments/" + id("A")), body("A")).andExpect(status().isForbidden());
        write(residentA, delete("/api/apartments/" + id("A")), Map.of()).andExpect(status().isForbidden());
        assertThat(apartments.existsByCode(prefix + "BLOCKED")).isFalse();
    }

    @Test
    void anonymousAndMissingCsrfRequestsAreBlocked() throws Exception {
        mvc.perform(get("/api/apartments")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/apartments/" + id("A"))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/apartments").session(admin).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body("BLOCKED")))).andExpect(status().isForbidden());
        var result = mvc.perform(get("/api/auth/csrf")).andReturn();
        write((MockHttpSession) result.getRequest().getSession(), post("/api/apartments"), body("BLOCKED"))
                .andExpect(status().isUnauthorized());
        assertThat(apartments.existsByCode(prefix + "BLOCKED")).isFalse();
    }

    @Test
    void invalidCodeFloorAreaAndLegacyFieldsAreRejectedOnCreateAndUpdate() throws Exception {
        var before = snapshot("A");
        var invalid = List.of(
                Map.entry("code", ""),
                Map.entry("code", "   "),
                Map.entry("code", "X".repeat(33)),
                Map.entry("area", "-1"),
                Map.entry("area", "0"),
                Map.entry("area", "70.001"),
                Map.entry("area", "100000000.00"),
                Map.entry("floor", 0),
                Map.entry("floor", 31),
                Map.entry("floor", 1.5)
        );
        for (var entry : invalid) {
            var request = body("INVALID");
            request.put(entry.getKey(), entry.getValue());
            write(admin, post("/api/apartments"), request).andExpect(status().isBadRequest());
            write(admin, put("/api/apartments/" + id("A")), request).andExpect(status().isBadRequest());
            assertThat(snapshot("A")).isEqualTo(before);
        }
        write(admin, post("/api/apartments"), Map.of()).andExpect(status().isBadRequest());
        assertThat(apartments.existsByCode(prefix + "INVALID")).isFalse();

        for (String legacyField : List.of("id", "status", "payerName", "payerPhone", "payerAddress", "ownerUserId",
                "occupied", "occupancyStatus", "householdId", "billingReady", "createdAt", "unknown")) {
            var request = body("A");
            request.put(legacyField, "unexpected");
            write(admin, put("/api/apartments/" + id("A")), request)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
        assertThat(snapshot("A")).isEqualTo(before);
    }

    @Test
    void decimalBoundariesAreNotRoundedAndRemainExact() throws Exception {
        for (String value : List.of("0.01", "70.25", "123456.78", "99999999.99")) {
            var request = body("A");
            request.put("area", value);
            write(admin, put("/api/apartments/" + id("A")), request)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.area").value(value));
            assertThat((BigDecimal) snapshot("A").get("area")).isEqualByComparingTo(value);
        }
    }

    @Test
    void noDeleteApiExistsAndBadQueryParamsReturnClientErrors() throws Exception {
        write(admin, delete("/api/apartments/" + id("A")), Map.of()).andExpect(status().isMethodNotAllowed());
        write(staff, delete("/api/apartments/" + id("A")), Map.of()).andExpect(status().isMethodNotAllowed());
        assertThat(apartments.existsByCode(prefix + "A")).isTrue();

        for (var entry : Map.of("q", "X".repeat(33), "floor", "31", "occupancy", "ACTIVE", "page", "-1", "size", "101", "sort", "status,asc").entrySet()) {
            mvc.perform(get("/api/apartments").session(admin).param(entry.getKey(), entry.getValue())).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/apartments").session(admin).param("floor", "0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/apartments").session(admin).param("floor", "1.5")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/apartments/bad").session(staff)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/apartments/9223372036854775807").session(staff)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("APARTMENT_NOT_FOUND"));
        write(admin, put("/api/apartments/9223372036854775807"), body("A")).andExpect(status().isNotFound());
    }

    @Test
    void databaseEnforcesUniqueCodePositiveAreaAndFloorRange1To30() {
        assertThatThrownBy(() -> insert("A", 3, "70")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insert("DB1", 3, "0"))
                .hasRootCauseInstanceOf(java.sql.SQLException.class).hasMessageContaining("ck_apartments_area");
        assertThatThrownBy(() -> insert("DB2", 0, "70"))
                .hasRootCauseInstanceOf(java.sql.SQLException.class).hasMessageContaining("ck_apartments_floor");
        assertThatThrownBy(() -> insert("DB3", 31, "70"))
                .hasRootCauseInstanceOf(java.sql.SQLException.class).hasMessageContaining("ck_apartments_floor");
    }

    @Test
    void callerRevokedBeforeWriteCannotCreateOrEditApartment() {
        jdbc.update("insert into users (username,password_hash,full_name,role,active,auth_version,created_at,updated_at) "
                + "select ?,password_hash,'Apartment Test Staff','STAFF',true,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6) from users where username='test_staff'", prefix + "_staff");
        var actor = SessionUser.from(users.findByUsername(prefix + "_staff").orElseThrow());
        var before = snapshot("A");
        jdbc.update("update users set auth_version=auth_version+1 where id=?", actor.id());
        var request = new ApartmentRequest(prefix + "X", 1, new BigDecimal("70"));
        assertThatThrownBy(() -> service.create(actor, request)).isInstanceOfSatisfying(ApartmentException.class,
                error -> assertThat(error.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> service.update(actor, id("A"), request)).isInstanceOf(ApartmentException.class);
        assertThat(snapshot("A")).isEqualTo(before);
        assertThat(apartments.existsByCode(prefix + "X")).isFalse();
    }
}
