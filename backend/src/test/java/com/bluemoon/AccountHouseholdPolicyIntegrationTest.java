package com.bluemoon;

import com.bluemoon.modules.household.dto.CreateHouseholdRequest;
import com.bluemoon.modules.household.service.HouseholdService;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class AccountHouseholdPolicyIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired HouseholdService service;
    @Autowired UserRepository users;
    @MockitoSpyBean ResidentRepository residents;
    String prefix;
    MockHttpSession admin;
    MockHttpSession staff;

    @BeforeEach void setup() throws Exception {
        prefix = "AP" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        admin = login("test_admin", "Admin-Test-Only-2026");
        staff = login("test_staff", "Staff-Test-Only-2026");
    }

    @AfterEach void cleanup() {
        Mockito.reset(residents);
        // TestDatabaseGuard restricts this cleanup to TEST_DB_URL; only this test's prefix is touched.
        jdbc.update("delete e from residence_events e join households h on e.household_id=h.id join apartments a on h.apartment_id=a.id where a.code like ?", prefix + "%");
        jdbc.update("delete e from residence_events e join apartments a on e.apartment_id=a.id where a.code like ?", prefix + "%");
        jdbc.update("delete q from residence_requests q join households h on q.household_id=h.id join apartments a on h.apartment_id=a.id where a.code like ?", prefix + "%");
        jdbc.update("delete rr from residence_registrations rr join households h on rr.household_id=h.id join apartments a on h.apartment_id=a.id where a.code like ?", prefix + "%");
        jdbc.update("delete r from residents r join households h on r.household_id=h.id join apartments a on h.apartment_id=a.id where a.code like ?", prefix + "%");
        jdbc.update("delete h from households h join apartments a on h.apartment_id=a.id where a.code like ?", prefix + "%");
        jdbc.update("delete from apartments where code like ?", prefix + "%");
        jdbc.update("delete from users where username like ?", prefix + "%");
    }

    MockHttpSession login(String username, String password) throws Exception {
        var initial = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) initial.getRequest().getSession();
        write(session, post("/api/auth/login"), Map.of("username", username, "password", password)).andExpect(status().isOk());
        return session;
    }

    ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, Object body) throws Exception {
        var token = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        var csrf = mapper.readTree(token.getResponse().getContentAsByteArray());
        return mvc.perform(request.session(session).header(csrf.get("headerName").asText(), csrf.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body)));
    }

    String identity() {
        return String.format(java.util.Locale.ROOT, "%012d", java.util.concurrent.ThreadLocalRandom.current().nextLong(100_000_000_000L, 999_999_999_999L));
    }

    Map<String, Object> payload(String suffix) {
        jdbc.update("insert into apartments(code,floor,area,created_at,updated_at) values(?,1,80,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))", prefix + suffix);
        Long apartment = jdbc.queryForObject("select id from apartments where code=?", Long.class, prefix + suffix);
        return Map.of("apartmentId", apartment, "moveInDate", "2026-11-01",
                "account", Map.of("username", prefix + suffix, "password", "Resident-Test-2026"),
                "representative", Map.of("fullName", "Policy Head", "birthDate", "1980-01-01", "gender", "MALE", "identityNumber", identity()),
                "members", List.of(
                        Map.of("fullName", "Policy Member", "birthDate", "2000-01-01", "gender", "FEMALE", "relationship", "Con", "identityNumber", identity()),
                        Map.of("fullName", "Policy Member Two", "birthDate", "2002-01-01", "gender", "MALE", "relationship", "Con", "identityNumber", identity())));
    }

    JsonNode intake(MockHttpSession manager, String suffix) throws Exception {
        return mapper.readTree(write(manager, post("/api/household-intake"), payload(suffix))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.members.length()").value(3))
                .andExpect(jsonPath("$.account.username").value(prefix + suffix)).andReturn().getResponse().getContentAsByteArray());
    }

    @Test void adminAndStaffStillIntakeResidentAndAllMembersAtomically() throws Exception {
        int index = 0;
        for (var manager : new MockHttpSession[]{admin, staff}) {
            String suffix = "intake" + index++;
            var household = intake(manager, suffix);
            String userId = household.path("account").path("id").asText();
            String householdId = household.path("id").asText();
            assertThat(jdbc.queryForObject("select role from users where id=?", String.class, userId)).isEqualTo("RESIDENT");
            assertThat(jdbc.queryForObject("select count(*) from residents where household_id=?", Integer.class, householdId)).isEqualTo(3);
            assertThat(jdbc.queryForObject("select count(*) from residence_events where household_id=? and event_type='MOVE_IN'", Integer.class, householdId)).isEqualTo(3);
            assertThat(jdbc.queryForObject("select count(*) from residence_requests where household_id=?", Integer.class, householdId)).isZero();
            var resident = login(prefix + suffix, "Resident-Test-2026");
            for (var operator : new MockHttpSession[]{admin, staff}) {
                mvc.perform(get("/api/users").session(operator).param("q", prefix + suffix))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].residing").value(true));
                write(operator, patch("/api/users/" + userId + "/status"), Map.of("active", false))
                        .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HOUSEHOLD_STILL_RESIDING"));
            }
            mvc.perform(get("/api/auth/me").session(resident)).andExpect(status().isOk());
            for (String role : new String[]{"ADMIN", "STAFF"}) {
                write(admin, patch("/api/users/" + userId + "/role"), Map.of("role", role))
                        .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RESIDENT_ROLE_IMMUTABLE"));
            }
            write(manager, post("/api/households/" + householdId + "/move-out"), Map.of("moveOutDate", "2026-11-20", "reason", "Policy test"))
                    .andExpect(status().isOk());
            mvc.perform(get("/api/auth/me").session(resident)).andExpect(status().isUnauthorized());
            write(manager, patch("/api/users/" + userId + "/status"), Map.of("active", true))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.residing").value(false));
            write(manager, patch("/api/users/" + userId + "/status"), Map.of("active", false)).andExpect(status().isOk());
            write(admin, patch("/api/users/" + userId + "/role"), Map.of("role", "ADMIN")).andExpect(status().isConflict());
        }
    }

    @Test void changeHeadStillCreatesResidentAndRevokesPreviousHeadSession() throws Exception {
        var household = intake(staff, "old");
        var oldSession = login(prefix + "old", "Resident-Test-2026");
        var result = write(staff, put("/api/households/" + household.path("id").asText() + "/representative"), Map.of(
                "residentId", household.path("members").get(1).path("id").asText(),
                "account", Map.of("username", prefix + "new", "password", "Resident-Test-2026"),
                "previousHeadMoveOut", false, "previousHeadRelationship", "Cha", "effectiveDate", "2026-11-10", "reason", "Policy test"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(household.path("id").asText()))
                .andExpect(jsonPath("$.account.username").value(prefix + "new")).andReturn();
        var changed = mapper.readTree(result.getResponse().getContentAsByteArray());
        assertThat(jdbc.queryForObject("select role from users where username=?", String.class, prefix + "new")).isEqualTo("RESIDENT");
        assertThat(jdbc.queryForObject("select count(*) from residents where household_id=? and relationship='HEAD' and active=true", Integer.class, household.path("id").asText())).isEqualTo(1);
        mvc.perform(get("/api/auth/me").session(oldSession)).andExpect(status().isUnauthorized());
        login(prefix + "new", "Resident-Test-2026");
        write(admin, patch("/api/users/" + changed.path("account").path("id").asText() + "/status"), Map.of("active", false))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HOUSEHOLD_STILL_RESIDING"));
    }

    @Test void failureAfterAccountAndHouseholdInsertStillRollsEverythingBack() {
        var request = mapper.convertValue(payload("rollback"), CreateHouseholdRequest.class);
        var actor = SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        Mockito.doThrow(new IllegalStateException("Policy rollback fixture")).when(residents).saveAndFlush(any());
        assertThatThrownBy(() -> service.create(actor, request)).isInstanceOf(IllegalStateException.class);
        assertThat(users.existsByUsername(prefix + "rollback")).isFalse();
        assertThat(jdbc.queryForObject("select count(*) from households where apartment_id=?", Integer.class, request.apartmentId())).isZero();
    }
}
