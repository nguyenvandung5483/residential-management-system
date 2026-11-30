package com.bluemoon;

import com.bluemoon.modules.apartment.dto.ApartmentRequest;
import com.bluemoon.modules.apartment.entity.ApartmentStatus;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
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
    @Autowired ApartmentRepository apartments;
    @Autowired ApartmentService service;
    @Autowired UserRepository users;
    private String prefix;
    private MockHttpSession admin;
    private MockHttpSession staff;

    @BeforeEach
    void setup() throws Exception {
        prefix = "T6" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT);
        insert("A", 1, "70.00", "ACTIVE");
        insert("B", 2, "80.50", "INACTIVE");
        admin = login("admin"); staff = login("staff");
    }
    @AfterEach
    void cleanup() {
        jdbc.update("update households h join apartments a on a.id=h.apartment_id set h.representative_id=null where left(a.code,?)=?", prefix.length(), prefix);
        jdbc.update("delete r from residents r join households h on h.id=r.household_id join apartments a on a.id=h.apartment_id where left(a.code,?)=?", prefix.length(), prefix);
        jdbc.update("delete h from households h join apartments a on a.id=h.apartment_id where left(a.code,?)=?", prefix.length(), prefix);
        jdbc.update("delete from apartments where left(code,?)=?", prefix.length(), prefix);
        jdbc.update("delete from users where left(username,?)=?", prefix.length(), prefix);
    }
    private void insert(String suffix, int floor, String area, String status) {
        jdbc.update("insert into apartments (code,floor,area,status,created_at,updated_at) values (?,?,?,?,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",
                prefix + suffix, floor, new BigDecimal(area), status);
    }
    private Long id(String suffix) { return jdbc.queryForObject("select id from apartments where code=?", Long.class, prefix + suffix); }
    private Map<String, Object> snapshot(String suffix) { return jdbc.queryForMap("select * from apartments where code=?", prefix + suffix); }
    private MockHttpSession login(String role) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession();
        var csrf = mapper.readTree(result.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session).header(csrf.get("headerName").asText(), csrf.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("username", "test_" + role,
                        "password", role.equals("admin") ? "Admin-Test-Only-2026" : "Staff-Test-Only-2026"))))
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
        return new HashMap<>(Map.of("code", prefix + suffix, "floor", 3, "area", "70.25", "status", "ACTIVE"));
    }

    @Test
    void bothRolesListFilterAndReadDetailsWithStringIdAndExactDecimal() throws Exception {
        for (var session : List.of(admin, staff)) {
            mvc.perform(get("/api/apartments").session(session).param("q", prefix).param("size", "1"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.totalPages").value(2))
                    .andExpect(jsonPath("$.items[0].code").value(prefix + "A")).andExpect(jsonPath("$.items[0].id").isString());
            mvc.perform(get("/api/apartments").session(session).param("q", prefix).param("size", "1").param("page", "1"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].code").value(prefix + "B"));
            mvc.perform(get("/api/apartments").session(session).param("q", prefix.toLowerCase(Locale.ROOT)).param("floor", "2").param("status", "INACTIVE"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].area").value("80.50"));
            mvc.perform(get("/api/apartments/" + id("A")).session(session)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.area").value("70.00")).andExpect(jsonPath("$.id").isString())
                    .andExpect(jsonPath("$.billingReady").value(false)).andExpect(jsonPath("$.payerName").isEmpty());
        }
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
    void staffCannotCreateEditOrDeleteApartments() throws Exception {
        var before = snapshot("A");
        write(staff, post("/api/apartments"), body("BLOCKED")).andExpect(status().isForbidden());
        write(staff, put("/api/apartments/" + id("A")), body("A")).andExpect(status().isForbidden());
        write(staff, delete("/api/apartments/" + id("A")), Map.of()).andExpect(status().isForbidden());
        assertThat(snapshot("A")).isEqualTo(before);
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
    void invalidAreaFloorAndCodeAreRejectedOnCreateAndUpdate() throws Exception {
        var before = snapshot("A");
        var invalid = List.of(Map.entry("area", "-1"), Map.entry("area", "0"), Map.entry("area", "70.001"),
                Map.entry("area", "100000.01"), Map.entry("floor", 0), Map.entry("floor", 101), Map.entry("floor", 1.5),
                Map.entry("status", "WRONG"),
                Map.entry("status", 0));
        for (var entry : invalid) {
            var request = body("INVALID"); request.put(entry.getKey(), entry.getValue());
            write(admin, post("/api/apartments"), request).andExpect(status().isBadRequest());
            write(admin, put("/api/apartments/" + id("A")), request).andExpect(status().isBadRequest());
            assertThat(snapshot("A")).isEqualTo(before);
        }
        write(admin, post("/api/apartments"), Map.of()).andExpect(status().isBadRequest());
        assertThat(apartments.existsByCode(prefix + "INVALID")).isFalse();
    }

    @Test
    void decimalBoundariesAreNotRoundedAndRemainExact() throws Exception {
        for (String value : List.of("0.01", "100000.00", "70.25")) {
            var request = body("A"); request.put("area", value);
            write(admin, put("/api/apartments/" + id("A")), request).andExpect(status().isOk()).andExpect(jsonPath("$.area").value(value));
            assertThat((BigDecimal) snapshot("A").get("area")).isEqualByComparingTo(value);
        }
    }

    @Test
    void payerIsOptionalCanBeClearedAndReadinessIsDerivedFromActiveNameAndPhone() throws Exception {
        var request = body("A");
        request.put("payerName", "  Nguyễn Người Chịu Phí  "); request.put("payerPhone", " +84901234567 "); request.put("payerAddress", "  Hà Nội  ");
        write(admin, put("/api/apartments/" + id("A")), request).andExpect(status().isOk())
                .andExpect(jsonPath("$.payerName").value("Nguyễn Người Chịu Phí")).andExpect(jsonPath("$.payerPhone").value("+84901234567"))
                .andExpect(jsonPath("$.payerAddress").value("Hà Nội")).andExpect(jsonPath("$.billingReady").value(true));
        request.put("status", "INACTIVE");
        write(admin, put("/api/apartments/" + id("A")), request).andExpect(status().isOk()).andExpect(jsonPath("$.billingReady").value(false));
        request.put("status", "ACTIVE"); request.put("payerName", " "); request.put("payerPhone", ""); request.put("payerAddress", null);
        write(admin, put("/api/apartments/" + id("A")), request).andExpect(status().isOk()).andExpect(jsonPath("$.payerName").isEmpty())
                .andExpect(jsonPath("$.payerPhone").isEmpty()).andExpect(jsonPath("$.payerAddress").isEmpty()).andExpect(jsonPath("$.billingReady").value(false));
    }

    @Test
    void invalidPayerAndInjectedFieldsCannotWritePartialChanges() throws Exception {
        var before = snapshot("A");
        for (var entry : Map.of("payerName", "N".repeat(121), "payerPhone", "123abc", "payerAddress", "X".repeat(256)).entrySet()) {
            var request = body("A"); request.put(entry.getKey(), entry.getValue());
            write(admin, put("/api/apartments/" + id("A")), request).andExpect(status().isBadRequest());
        }
        for (String field : List.of("id", "occupied", "householdId", "billingReady", "createdAt", "unknown")) {
            var request = body("A"); request.put(field, "unexpected");
            write(admin, put("/api/apartments/" + id("A")), request).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
        assertThat(snapshot("A")).isEqualTo(before);
    }

    @Test
    void inactiveApartmentIsRetainedAndNoDeleteApiExists() throws Exception {
        Long id = id("A"); var before = snapshot("A"); var request = body("A"); request.put("status", "INACTIVE");
        write(admin, put("/api/apartments/" + id), request).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INACTIVE"));
        mvc.perform(get("/api/apartments/" + id).session(staff)).andExpect(status().isOk());
        write(admin, delete("/api/apartments/" + id), Map.of()).andExpect(status().isMethodNotAllowed());
        assertThat(snapshot("A").get("id")).isEqualTo(before.get("id"));
        assertThat(snapshot("A").get("created_at")).isEqualTo(before.get("created_at"));
    }

    @Test
    void badFiltersIdentifiersAndMissingTargetsReturnClientErrors() throws Exception {
        for (var entry : Map.of("q", "X".repeat(33), "floor", "101", "status", "WRONG", "page", "-1", "size", "101", "sort", "payerPhone,asc").entrySet()) {
            mvc.perform(get("/api/apartments").session(admin).param(entry.getKey(), entry.getValue())).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/apartments").session(admin).param("floor", "1.5")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/apartments/bad").session(staff)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/apartments/9223372036854775807").session(staff)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("APARTMENT_NOT_FOUND"));
        write(admin, put("/api/apartments/9223372036854775807"), body("A")).andExpect(status().isNotFound());
    }

    @Test
    void databaseEnforcesUniqueCodePositiveAreaAndFloorRange() {
        assertThatThrownBy(() -> insert("A", 3, "70", "ACTIVE")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insert("DB", 3, "0", "ACTIVE"))
                .hasRootCauseInstanceOf(java.sql.SQLException.class).hasMessageContaining("ck_apartments_area");
        assertThatThrownBy(() -> insert("DB", 0, "70", "ACTIVE"))
                .hasRootCauseInstanceOf(java.sql.SQLException.class).hasMessageContaining("ck_apartments_floor");
    }

    @Test
    void householdCreationMembershipAndPermissionsAreConsistent() throws Exception {
        var member = Map.of("fullName", "Test Resident", "birthDate", "2015-01-01", "gender", "OTHER", "relationship", "Con");
        Long head = owner("head");
        var body = Map.of("apartmentId", id("A"), "name", "Test household", "ownerUserId", head);
        write(staff, post("/api/households"), body).andExpect(status().isForbidden());
        write(admin, post("/api/households"), Map.of("apartmentId", id("B"), "name", "Test household", "ownerUserId", head)).andExpect(status().isBadRequest());
        var created = write(admin, post("/api/households"), body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberCount").value(0)).andReturn();
        String householdId = mapper.readTree(created.getResponse().getContentAsString()).get("id").asText();
        write(admin, post("/api/households"), body).andExpect(status().isConflict());
        write(admin, post("/api/households/" + householdId + "/members"), member)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.memberCount").value(1));
        mvc.perform(get("/api/households/" + householdId).session(staff)).andExpect(status().isOk())
                .andExpect(jsonPath("$.members.length()").value(1));
        mvc.perform(get("/api/residents").session(staff).param("householdId", householdId))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        write(admin, put("/api/households/" + householdId + "/representative"), Map.of("residentId", Long.MAX_VALUE))
                .andExpect(status().isBadRequest());
        var ownerSession = ownerLogin("head");
        mvc.perform(get("/api/households").session(ownerSession)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        write(ownerSession, post("/api/households/" + householdId + "/members"), member)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.memberCount").value(2));
        owner("otherOwner");
        var otherOwner = ownerLogin("otherOwner");
        mvc.perform(get("/api/households").session(otherOwner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/households/" + householdId).session(otherOwner)).andExpect(status().isNotFound());
        write(otherOwner, post("/api/households/" + householdId + "/members"), member).andExpect(status().isNotFound());
    }

    @Test
    void ownerCreatesHouseholdForAssignedApartmentAndResidentHasPersonalAccessOnly() throws Exception {
        Long ownerId = owner("creator");
        write(admin, put("/api/apartments/" + id("A") + "/owner"), Map.of("userId", ownerId)).andExpect(status().isOk());
        var ownerSession = ownerLogin("creator");
        var household = Map.of("apartmentId", id("A"), "name", "Hộ của chủ hộ", "ownerUserId", Long.MAX_VALUE);
        write(ownerSession, post("/api/households"), household).andExpect(status().isCreated())
                .andExpect(jsonPath("$.ownerUserId").value(ownerId.toString()));

        var created = write(admin, post("/api/users"), Map.of("username", prefix + "resident",
                "password", "Resident-Test-2026", "fullName", "Test Resident", "role", "RESIDENT"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("RESIDENT"));
        assertThat(created).isNotNull();
        var residentSession = loginAccount(prefix + "resident", "Resident-Test-2026", "RESIDENT");
        mvc.perform(get("/api/users/me").session(residentSession)).andExpect(status().isOk());
        mvc.perform(get("/api/households").session(residentSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/apartments").session(residentSession)).andExpect(status().isForbidden());
        write(residentSession, post("/api/households"), household).andExpect(status().isForbidden());
    }

    private Long owner(String suffix) throws Exception {
        var response = write(admin, post("/api/users"), Map.of("username", prefix + suffix,
                "password", "Owner-Test-Only-2026", "fullName", prefix + suffix, "role", "OWNER"))
                .andExpect(status().isCreated()).andReturn();
        return mapper.readTree(response.getResponse().getContentAsString()).get("id").asLong();
    }
    private MockHttpSession ownerLogin(String suffix) throws Exception {
        return loginAccount(prefix + suffix, "Owner-Test-Only-2026", "OWNER");
    }
    private MockHttpSession loginAccount(String username, String password, String role) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession();
        write(session, post("/api/auth/login"), Map.of("username", username, "password", password))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value(role));
        return session;
    }
    @Test
    void ownerSearchOnlyReturnsActiveOwnerAccounts() throws Exception {
        Long first = owner("owner1"), locked = owner("owner2");
        write(admin, patch("/api/users/" + locked + "/status"), Map.of("active", false)).andExpect(status().isOk());
        mvc.perform(get("/api/apartments/owner-candidates").session(admin).param("q", prefix))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(first.toString()));
        mvc.perform(get("/api/apartments/owner-candidates").session(admin).param("q", "%"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/apartments/owner-candidates").session(staff)).andExpect(status().isForbidden());
        mvc.perform(get("/api/apartments/owner-candidates").session(ownerLogin("owner1"))).andExpect(status().isForbidden());
    }
    @Test
    void ownerOnlyReadsAssignedApartmentsAndCannotManageAccountsOrAssign() throws Exception {
        Long ownerId = owner("owner");
        var session = ownerLogin("owner");
        write(admin, put("/api/apartments/" + id("A") + "/owner"), Map.of("userId", ownerId))
                .andExpect(status().isOk()).andExpect(jsonPath("$.owner.id").value(ownerId.toString()));
        mvc.perform(get("/api/apartments").session(session).param("q", prefix))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/apartments/" + id("A")).session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/apartments/" + id("B")).session(session)).andExpect(status().isNotFound());
        mvc.perform(get("/api/users").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/users/me").session(session)).andExpect(status().isOk());
        write(session, put("/api/apartments/" + id("A")), body("A")).andExpect(status().isForbidden());
        write(session, put("/api/apartments/" + id("A") + "/owner"), Map.of("userId", ownerId)).andExpect(status().isForbidden());
        write(staff, put("/api/apartments/" + id("A") + "/owner"), Map.of("userId", ownerId)).andExpect(status().isForbidden());
        write(admin, patch("/api/users/" + ownerId + "/status"), Map.of("active", false)).andExpect(status().isOk());
        mvc.perform(get("/api/apartments").session(session)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/apartments/" + id("A")).session(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.owner.active").value(false));
    }
    @Test
    void assignmentIsIdempotentPreservedOnEditAndCannotOverwriteOrChangeLinkedRole() throws Exception {
        Long first = owner("owner1"), second = owner("owner2");
        for (int i = 0; i < 2; i++) {
            write(admin, put("/api/apartments/" + id("A") + "/owner"), Map.of("userId", first)).andExpect(status().isOk());
        }
        write(admin, put("/api/apartments/" + id("A") + "/owner"), Map.of("userId", second))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWNER_ALREADY_ASSIGNED"));
        write(admin, put("/api/apartments/" + id("A")), body("A"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.owner.id").value(first.toString()))
                .andExpect(jsonPath("$.payerName").isEmpty());
        write(admin, patch("/api/users/" + first + "/role"), Map.of("role", "STAFF"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWNER_HAS_APARTMENTS"));
    }
    @Test
    void assignmentRejectsInvalidInactiveAndNonOwnerTargetsAndRequiresCsrf() throws Exception {
        Long ownerId = owner("owner");
        String path = "/api/apartments/" + id("A") + "/owner";
        write(admin, put("/api/apartments/" + id("B") + "/owner"), Map.of("userId", ownerId)).andExpect(status().isBadRequest());
        write(admin, put(path), Map.of("userId", users.findByUsername("test_staff").orElseThrow().getId())).andExpect(status().isBadRequest());
        for (var body : List.<Map<String, ?>>of(Map.of(), Map.of("userId", -1), Map.of("userId", Long.MAX_VALUE),
                Map.of("userId", ownerId, "role", "ADMIN"))) {
            write(admin, put(path), body).andExpect(status().isBadRequest());
        }
        mvc.perform(put(path).session(admin).contentType(MediaType.APPLICATION_JSON).content("{\"userId\":" + ownerId + "}"))
                .andExpect(status().isForbidden());
        write(admin, patch("/api/users/" + ownerId + "/status"), Map.of("active", false)).andExpect(status().isOk());
        write(admin, put(path), Map.of("userId", ownerId)).andExpect(status().isBadRequest());
        assertThat(snapshot("A").get("owner_user_id")).isNull();
    }

    private SessionUser extraAdmin() {
        jdbc.update("insert into users (username,password_hash,full_name,role,active,auth_version,created_at,updated_at) "
                + "select ?,password_hash,'Apartment Test Admin','ADMIN',true,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6) from users where username='test_admin'", prefix + "_admin");
        return SessionUser.from(users.findByUsername(prefix + "_admin").orElseThrow());
    }

    @Test
    void callerRevokedBeforeWriteCannotCreateOrEditApartment() {
        var actor = extraAdmin();
        var before = snapshot("A");
        jdbc.update("update users set auth_version=auth_version+1 where id=?", actor.id());
        var request = new ApartmentRequest(prefix + "X", 1, new BigDecimal("70"), ApartmentStatus.ACTIVE, null, null, null);
        assertThatThrownBy(() -> service.create(actor, request)).isInstanceOfSatisfying(ApartmentException.class,
                error -> assertThat(error.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> service.update(actor, id("A"), request)).isInstanceOf(ApartmentException.class);
        assertThat(snapshot("A")).isEqualTo(before);
        assertThat(apartments.existsByCode(prefix + "X")).isFalse();
    }


    @Test
    void generatesUniqueCodesAndPreservesCodeOnUpdate() throws Exception {
        String firstCode = null;
        for (int i = 0; i < 2; i++) {
            var result = write(admin, post("/api/apartments"), body("IGNORED")).andExpect(status().isCreated()).andReturn();
            var created = mapper.readTree(result.getResponse().getContentAsString());
            String code = created.get("code").asText();
            try {
                assertThat(code).matches("CH-[0-9]{6,}").isNotEqualTo(firstCode);
                write(admin, put("/api/apartments/" + created.get("id").asText()), body("CHANGED"))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(code));
                firstCode = code;
            } finally { jdbc.update("delete from apartments where id=?", created.get("id").asLong()); }
        }
    }}
