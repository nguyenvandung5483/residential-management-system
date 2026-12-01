package com.bluemoon;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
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
class HouseholdContactIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    String prefix;
    MockHttpSession admin;

    @BeforeEach void setup() throws Exception {
        prefix = "TC" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        admin = login("test_admin", "Admin-Test-Only-2026");
    }

    @AfterEach void cleanup() {
        jdbc.update("delete q from residence_requests q join users u on u.id=q.requested_by where u.username like ?", prefix+"%");
        jdbc.update("update households h join apartments a on a.id=h.apartment_id set h.representative_resident_id=null where a.code like ?", prefix+"%");
        jdbc.update("delete r from residents r join households h on h.id=r.household_id join apartments a on a.id=h.apartment_id where a.code like ?", prefix+"%");
        jdbc.update("delete h from households h join apartments a on a.id=h.apartment_id where a.code like ?", prefix+"%");
        jdbc.update("delete from apartments where code like ?", prefix+"%");
        jdbc.update("delete from users where username like ?", prefix+"%");
    }

    MockHttpSession login(String username, String password) throws Exception {
        var initial = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) initial.getRequest().getSession();
        write(session, post("/api/auth/login"), Map.of("username", username, "password", password)).andExpect(status().isOk());
        return session;
    }

    ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        var csrf = mapper.readTree(result.getResponse().getContentAsString());
        return mvc.perform(request.session(session).header(csrf.get("headerName").asText(), csrf.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body)));
    }

    JsonNode intake(String suffix) throws Exception {
        jdbc.update("insert into apartments(code,floor,area,status,created_at,updated_at) values(?,1,80,'ACTIVE',UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))", prefix+suffix);
        Long apartment = jdbc.queryForObject("select id from apartments where code=?", Long.class, prefix+suffix);
        var result = write(admin, post("/api/households"), Map.of("apartmentId", apartment,
            "representative", Map.of("fullName", "Head "+suffix, "phone", "0900000001"),
            "account", Map.of("username", prefix+suffix, "password", "abc123", "email", "head@example.test")))
            .andExpect(status().isCreated()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsByteArray());
    }

    @Test void residentCannotBeLockedUntilHouseholdMovesOut() throws Exception {
        var own = intake("A");
        var session = login(prefix+"A", "abc123");
        Long accountId = jdbc.queryForObject("select id from users where username=?", Long.class, prefix+"A");
        var staff = login("test_staff", "Staff-Test-Only-2026");
        var before = jdbc.queryForMap("select active,auth_version from users where id=?", accountId);
        for (var manager : new MockHttpSession[]{admin, staff}) {
            write(manager, patch("/api/users/"+accountId+"/status"), Map.of("active", false))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HOUSEHOLD_STILL_RESIDING"));
        }
        assertThat(jdbc.queryForMap("select active,auth_version from users where id=?", accountId)).isEqualTo(before);
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
        // Test fixture simulates the completed move-out; phase 7 implements the actual workflow.
        jdbc.update("update households set status='INACTIVE' where id=?", own.path("id").asLong());
        write(staff, patch("/api/users/"+accountId+"/status"), Map.of("active", false)).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test void intakeAndProfileUseSingleContactSourcesAndProtectIdentity() throws Exception {
        var household = intake("A");
        var resident = login(prefix+"A", "abc123");
        String headId = household.path("representative").path("id").asText();
        assertThat(jdbc.queryForObject("select email from users where username=?", String.class, prefix+"A")).isEqualTo("head@example.test");
        assertThat(jdbc.queryForObject("select phone from users where username=?", String.class, prefix+"A")).isNull();
        assertThat(jdbc.queryForObject("select count(*) from information_schema.columns where table_schema=database() and table_name='residents' and column_name='email'", Integer.class)).isZero();
        write(resident, put("/api/users/me"), Map.of("fullName", "Head A", "email", "new@example.test", "phone", "+84901234567"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.phone").value("+84901234567"));
        assertThat(jdbc.queryForObject("select phone from residents where id=?", String.class, headId)).isEqualTo("+84901234567");
        assertThat(jdbc.queryForObject("select phone from users where username=?", String.class, prefix+"A")).isNull();
        write(resident, put("/api/users/me"), Map.of("fullName", "Forged name", "email", "forged@example.test", "phone", "0900000002"))
            .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select email from users where username=?", String.class, prefix+"A")).isEqualTo("new@example.test");
        mvc.perform(get("/api/users/me").session(resident)).andExpect(jsonPath("$.fullName").value("Head A"));
        write(resident, put("/api/household-contacts/members/"+headId+"/phone"), Map.of("phone", " "))
            .andExpect(status().isOk()).andExpect(jsonPath("$.phone").isEmpty());
        mvc.perform(get("/api/users/me").session(resident)).andExpect(jsonPath("$.phone").isEmpty());
    }

    @Test void residentCanUpdateMembersButCannotReadOrWriteAnotherHouseholdOrInjectFields() throws Exception {
        var own = intake("A");
        var other = intake("B");
        var session = login(prefix+"A", "abc123");
        var memberResult = write(admin, post("/api/residents"), Map.of("householdId", own.path("id").asLong(), "fullName", "Child", "relationship", "Con"))
            .andExpect(status().isCreated()).andReturn();
        String memberId = mapper.readTree(memberResult.getResponse().getContentAsByteArray()).path("id").asText();
        String otherId = other.path("representative").path("id").asText();
        mvc.perform(get("/api/household-contacts").session(session)).andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));
        write(session, put("/api/household-contacts/members/"+memberId+"/phone"), Map.of("phone", "0900000003"))
            .andExpect(status().isOk());
        for (String target : new String[]{otherId, "9223372036854775807"}) {
            write(session, put("/api/household-contacts/members/"+target+"/phone"), Map.of("phone", "0900000004"))
                .andExpect(status().isNotFound());
        }
        for (String field : new String[]{"fullName", "dateOfBirth", "gender", "nationalId", "relationship", "status", "householdId", "email"}) {
            write(session, put("/api/household-contacts/members/"+memberId+"/phone"), Map.of("phone", "0900000005", field, "forged"))
                .andExpect(status().isBadRequest());
        }
        write(session, put("/api/household-contacts/members/"+memberId+"/phone"), Map.of("phone", "bad"))
            .andExpect(status().isBadRequest());
        write(session, put("/api/residents/"+memberId), Map.of("fullName", "Forged", "relationship", "HEAD"))
            .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select phone from residents where id=?", String.class, memberId)).isEqualTo("0900000003");
        assertThat(jdbc.queryForObject("select phone from residents where id=?", String.class, otherId)).isEqualTo("0900000001");
        jdbc.update("update residents set status='MOVED_OUT' where id=?", memberId);
        write(session, put("/api/household-contacts/members/"+memberId+"/phone"), Map.of("phone", "0900000006"))
            .andExpect(status().isNotFound());
        jdbc.update("update users set active=false, auth_version=auth_version+1 where username=?", prefix+"A");
        mvc.perform(get("/api/household-contacts").session(session)).andExpect(status().isUnauthorized());
    }

    @Test void residentEmailCannotBeSentToMemberApiAndHeadCannotBeAddedTwice() throws Exception {
        var own = intake("A");
        write(admin, post("/api/residents"), Map.of("householdId", own.path("id").asLong(), "fullName", "Second head", "relationship", "HEAD"))
            .andExpect(status().isBadRequest());
        write(admin, post("/api/residents"), Map.of("householdId", own.path("id").asLong(), "fullName", "Child", "relationship", "Con", "email", "child@example.test"))
            .andExpect(status().isBadRequest());
    }

    @Test void changingHeadCreatesSeparateAccountAndRevokesOldContactAccess() throws Exception {
        var own = intake("A");
        var oldSession = login(prefix+"A", "abc123");
        var result = write(admin, post("/api/residents"), Map.of("householdId", own.path("id").asLong(),
            "fullName", "New head", "relationship", "Spouse", "phone", "0900000009"))
            .andExpect(status().isCreated()).andReturn();
        String nextId = mapper.readTree(result.getResponse().getContentAsByteArray()).path("id").asText();
        write(admin, put("/api/households/"+own.path("id").asText()+"/representative"), Map.of("residentId", Long.valueOf(nextId),
            "account", Map.of("username", prefix+"new", "password", "abc123", "email", "new@example.test")))
            .andExpect(status().isOk());
        mvc.perform(get("/api/household-contacts").session(oldSession)).andExpect(status().isUnauthorized());
        var newSession = login(prefix+"new", "abc123");
        mvc.perform(get("/api/users/me").session(newSession)).andExpect(status().isOk())
            .andExpect(jsonPath("$.phone").value("0900000009")).andExpect(jsonPath("$.email").value("new@example.test"));
        assertThat(jdbc.queryForObject("select count(*) from users where username like ? and phone is not null", Integer.class, prefix+"%")).isZero();
    }

    @Test void identityChangesRequireReviewAndDoNotOverwriteNewContactPhone() throws Exception {
        var own=intake("A"); var other=intake("B");
        var session=login(prefix+"A","abc123");
        String headId=own.path("representative").path("id").asText();
        Map<String,Object> data=Map.of("fullName","Approved name","relationship","HEAD","status","TEMPORARY_ABSENT");
        write(session,post("/api/residence-requests"),Map.of("residentId",other.path("representative").path("id").asLong(),"reason","Correction","data",data))
            .andExpect(status().isNotFound());
        write(session,post("/api/residence-requests"),Map.of("residentId",Long.valueOf(headId),"reason","Correction","data",data))
            .andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("select full_name from residents where id=?",String.class,headId)).isEqualTo("Head A");
        Long requestId=jdbc.queryForObject("select id from residence_requests where resident_id=?",Long.class,headId);
        write(session,put("/api/residence-requests/"+requestId+"/review"),Map.of("approved",true)).andExpect(status().isForbidden());
        write(session,put("/api/household-contacts/members/"+headId+"/phone"),Map.of("phone","0900000088")).andExpect(status().isOk());
        var staff=login("test_staff","Staff-Test-Only-2026");
        write(staff,put("/api/residence-requests/"+requestId+"/review"),Map.of("approved",true)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select full_name from residents where id=?",String.class,headId)).isEqualTo("Approved name");
        mvc.perform(get("/api/auth/me").session(session)).andExpect(jsonPath("$.fullName").value("Approved name"));
        assertThat(jdbc.queryForObject("select phone from residents where id=?",String.class,headId)).isEqualTo("0900000088");
        write(admin,put("/api/residence-requests/"+requestId+"/review"),Map.of("approved",true)).andExpect(status().isConflict());
        mvc.perform(get("/api/residence-requests").session(login(prefix+"B","abc123"))).andExpect(jsonPath("$.length()").value(0));
        write(session,post("/api/residence-requests"),Map.of("residentId",Long.valueOf(headId),"reason","Correction","data",data)).andExpect(status().isCreated());
        Long pending=jdbc.queryForObject("select max(id) from residence_requests where resident_id=?",Long.class,headId);
        write(admin,put("/api/residence-requests/"+pending+"/review"),Map.of("approved",false)).andExpect(status().isBadRequest());
        write(admin,put("/api/residence-requests/"+pending+"/review"),Map.of("approved",false,"note","Not verified")).andExpect(status().isOk());
        write(session,post("/api/residence-requests"),Map.of("residentId",Long.valueOf(headId),"reason","Correction","data",data)).andExpect(status().isCreated());
        Long cancel=jdbc.queryForObject("select max(id) from residence_requests where resident_id=?",Long.class,headId);
        write(session,put("/api/residence-requests/"+cancel+"/cancel"),Map.of()).andExpect(status().isOk());
        write(admin,put("/api/residence-requests/"+cancel+"/review"),Map.of("approved",true)).andExpect(status().isConflict());
    }
}
