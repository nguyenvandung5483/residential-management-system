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
        jdbc.update("delete e from residence_events e join households h on e.household_id=h.id join apartments a on a.id=h.apartment_id where a.code like ?", prefix+"%");
        jdbc.update("delete e from residence_events e join apartments a on a.id=e.apartment_id where a.code like ?", prefix+"%");
        jdbc.update("delete q from residence_requests q join users u on u.id=q.requested_by where u.username like ?", prefix+"%");
        jdbc.update("delete rr from residence_registrations rr join households h on rr.household_id=h.id join apartments a on a.id=h.apartment_id where a.code like ?", prefix+"%");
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

    private static final java.util.concurrent.atomic.AtomicLong IDENTITY_SEQ =
            new java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis() % 8_000_000_000L);

    String nextIdentity() {
        return String.format("08%010d", IDENTITY_SEQ.incrementAndGet() % 10_000_000_000L);
    }

    JsonNode intake(String suffix) throws Exception {
        jdbc.update("insert into apartments(code,floor,area,created_at,updated_at) values(?,1,80,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))", prefix+suffix);
        Long apartment = jdbc.queryForObject("select id from apartments where code=?", Long.class, prefix+suffix);
        var result = write(admin, post("/api/households"), Map.of(
                "apartmentId", apartment,
                "moveInDate", "2026-11-01",
                "representative", Map.of(
                        "fullName", "Head "+suffix,
                        "birthDate", "1990-01-01",
                        "gender", "MALE",
                        "phone", "0900000001",
                        "identityNumber", nextIdentity()),
                "account", Map.of("username", prefix+suffix, "password", "abc123", "email", "head@example.test")))
            .andExpect(status().isCreated()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsByteArray());
    }

    @Test void addMemberRequiresApprovalAndDoesNotCreateLoginAccount() throws Exception {
        var own = intake("ADD");
        var session = login(prefix+"ADD", "abc123");
        Long householdId = own.path("id").asLong();
        int accounts = jdbc.queryForObject("select count(*) from users", Integer.class);
        var data = Map.of("fullName", "Thành viên mới", "birthDate", "2010-05-20", "gender", "FEMALE", "relationship", "Con", "identityNumber", nextIdentity());
        var body = Map.of("reason", "Bổ sung thành viên", "data", data, "phone", "0901234567", "startDate", "2026-11-15", "note", "Ghi chú thành viên");
        write(session, post("/api/residence-requests/add-member"), body).andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("select count(*) from residents where household_id=?", Integer.class, householdId)).isEqualTo(1);
        // Intake created 1 MOVE_IN event (plus registration event) for the household head; add-member request must not create another before approval.
        assertThat(jdbc.queryForObject("select count(*) from residence_events where household_id=? and event_type='MOVE_IN'", Integer.class, householdId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from residence_events where household_id=?", Integer.class, householdId)).isEqualTo(2);
        mvc.perform(get("/api/household-contacts/household").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.memberCount").value(1));
        mvc.perform(get("/api/households/me").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(householdId.toString()));
        mvc.perform(get("/api/residence-requests/mine").session(session).param("status","PENDING").param("requestType","ADD_RESIDENT"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statistics.PENDING").value(1)).andExpect(jsonPath("$.totalElements").value(1));
        var listed = mvc.perform(get("/api/residence-requests").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].requestType").value("ADD_RESIDENT"))
                .andExpect(jsonPath("$[0].residentName").value("Thành viên mới")).andReturn();
        String requestId = mapper.readTree(listed.getResponse().getContentAsByteArray()).get(0).path("id").asText();
        write(session, put("/api/residence-requests/"+requestId+"/review"), Map.of("approved", true)).andExpect(status().isForbidden());
        var staff = login("test_staff", "Staff-Test-Only-2026");
        write(staff, put("/api/residence-requests/"+requestId+"/review"), Map.of("approved", true)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from residents where household_id=?", Integer.class, householdId)).isEqualTo(2);
        assertThat(jdbc.queryForObject("select phone from residents where household_id=? and relationship='Con'", String.class, householdId)).isEqualTo("0901234567");
        assertThat(jdbc.queryForObject("select count(*) from users", Integer.class)).isEqualTo(accounts);
        assertThat(jdbc.queryForObject("select count(*) from residence_events where household_id=? and event_type='MOVE_IN' and effective_date='2026-11-15'", Integer.class, householdId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select note from residents where household_id=? and relationship='Con'", String.class, householdId)).isEqualTo("Ghi chú thành viên");
        mvc.perform(get("/api/household-contacts/household").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.memberCount").value(2));
        write(admin, put("/api/residence-requests/"+requestId+"/review"), Map.of("approved", true)).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select count(*) from residents where household_id=?", Integer.class, householdId)).isEqualTo(2);
    }

    @Test void addMemberRejectsHeadInjectionAndHonoursCancellationRejectionAndStaleHousehold() throws Exception {
        var own = intake("ADD2");
        var session = login(prefix+"ADD2", "abc123");
        var other = intake("OTHER");
        var otherSession = login(prefix+"OTHER", "abc123");
        var data = new HashMap<String,Object>(Map.of("fullName", "Child", "relationship", "Con", "birthDate", "2010-05-20", "gender", "FEMALE", "identityNumber", nextIdentity()));
        var body = new HashMap<String,Object>(Map.of("reason", "Bổ sung", "data", data, "startDate", "2026-11-15"));
        data.put("relationship", "HEAD");
        write(session, post("/api/residence-requests/add-member"), body).andExpect(status().isBadRequest());
        data.put("relationship", "Con");
        body.put("householdId", other.path("id").asLong());
        write(session, post("/api/residence-requests/add-member"), body).andExpect(status().isBadRequest());
        body.remove("householdId");
        for (String action : new String[]{"cancel", "reject", "stale"}) {
            write(session, post("/api/residence-requests/add-member"), body).andExpect(status().isCreated());
            Long requestId = jdbc.queryForObject("select max(id) from residence_requests where household_id=?", Long.class, own.path("id").asLong());
            write(otherSession, put("/api/residence-requests/"+requestId+"/cancel"), Map.of()).andExpect(status().isConflict());
            if (action.equals("cancel")) {
                write(session, put("/api/residence-requests/"+requestId+"/cancel"), Map.of()).andExpect(status().isOk());
                write(admin, put("/api/residence-requests/"+requestId+"/review"), Map.of("approved", true)).andExpect(status().isConflict());
            } else if (action.equals("reject")) {
                write(admin, put("/api/residence-requests/"+requestId+"/review"), Map.of("approved", false, "note", "Thiếu giấy tờ")).andExpect(status().isOk());
            } else {
                jdbc.update("update households set move_out_date='2026-11-20' where id=?", own.path("id").asLong());
                write(admin, put("/api/residence-requests/"+requestId+"/review"), Map.of("approved", true)).andExpect(status().isConflict());
                assertThat(jdbc.queryForObject("select status from residence_requests where id=?", String.class, requestId)).isEqualTo("PENDING");
            }
        }
        assertThat(jdbc.queryForObject("select count(*) from residents where household_id=?", Integer.class, own.path("id").asLong())).isEqualTo(1);
    }

    @Test void ownRequestsStatisticsPaginationAndStatusFiltersNeverIncludeOtherHouseholds() throws Exception {
        var own=intake("STATS"); var other=intake("SECRET");
        var session=login(prefix+"STATS","abc123");
        Long account=jdbc.queryForObject("select user_id from households where id=?",Long.class,own.path("id").asLong());
        Long otherAccount=jdbc.queryForObject("select user_id from households where id=?",Long.class,other.path("id").asLong());
        for(int i=0;i<25;i++) jdbc.update("insert into residence_requests(household_id,resident_id,request_data,before_snapshot,reason,requested_by,status) values(?,?,JSON_OBJECT('fullName','Stats'),JSON_OBJECT(),'Stats',?,?)",
                own.path("id").asLong(),own.path("representative").path("id").asLong(),account,i<21?"PENDING":i==21?"APPROVED":i==22?"REJECTED":"CANCELLED");
        jdbc.update("insert into residence_requests(household_id,resident_id,request_data,before_snapshot,reason,requested_by) values(?,?,JSON_OBJECT('fullName','Secret'),JSON_OBJECT(),'Secret',?)",
                other.path("id").asLong(),other.path("representative").path("id").asLong(),otherAccount);
        mvc.perform(get("/api/residence-requests/mine").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(25)).andExpect(jsonPath("$.items.length()").value(20))
                .andExpect(jsonPath("$.statistics.PENDING").value(21)).andExpect(jsonPath("$.statistics.APPROVED").value(1))
                .andExpect(jsonPath("$.statistics.REJECTED").value(1)).andExpect(jsonPath("$.statistics.CANCELLED").value(2));
        mvc.perform(get("/api/residence-requests/mine").session(session).param("status","CANCELLED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.statistics.PENDING").value(21));
        mvc.perform(get("/api/residence-requests/mine").session(session).param("page","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(5));
        mvc.perform(get("/api/residence-requests/mine").session(session).param("status","FAKE")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/household-contacts/household").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(own.path("id").asText())).andExpect(jsonPath("$.memberCount").value(1));
        mvc.perform(get("/api/household-contacts/household").session(admin)).andExpect(status().isForbidden());
        mvc.perform(get("/api/households/me").session(admin)).andExpect(status().isForbidden());
        var changed=Map.of("fullName","Head STATS","birthDate","1990-01-01","gender","MALE","relationship","HEAD","identityNumber",own.path("representative").path("identityNumber").asText(),"status","TEMPORARY_ABSENT");
        write(session,post("/api/residence-requests"),Map.of("residentId",own.path("representative").path("id").asLong(),"reason","Invalid registration","data",changed)).andExpect(status().isBadRequest());
    }

    @Test void addMemberStartDateMustBeExplicitAndCompatibleWithHouseholdAndBirthDate() throws Exception {
        var own=intake("DATES"); var session=login(prefix+"DATES","abc123");
        var details=Map.of("fullName","New member","relationship","Con","birthDate","2010-01-01","gender","MALE","identityNumber",nextIdentity());
        var body=new HashMap<String,Object>(Map.of("reason","Test dates","data",details));
        write(session,post("/api/residence-requests/add-member"),body).andExpect(status().isBadRequest());
        for(String date:new String[]{"2009-01-01","2026-10-01","2999-01-01"}) {
            body.put("startDate",date);
            write(session,post("/api/residence-requests/add-member"),body).andExpect(status().isBadRequest());
        }
        assertThat(jdbc.queryForObject("select count(*) from residence_requests where household_id=?",Integer.class,own.path("id").asLong())).isZero();
        assertThat(jdbc.queryForObject("select count(*) from residence_events where household_id=? and event_type='MOVE_IN' and effective_date<>'2026-11-01'",Integer.class,own.path("id").asLong())).isZero();
    }

    @Test void concurrentApprovalAddsExactlyOneMemberAndEvent() throws Exception {
        var own=intake("RACE"); var session=login(prefix+"RACE","abc123");
        var staff=login("test_staff","Staff-Test-Only-2026");
        var details=Map.of("fullName","Concurrent member","relationship","Con","birthDate","2010-01-01","gender","MALE","identityNumber",nextIdentity());
        write(session,post("/api/residence-requests/add-member"),Map.of("reason","Concurrent approval","data",details,"startDate","2026-11-15")).andExpect(status().isCreated());
        Long requestId=jdbc.queryForObject("select id from residence_requests where household_id=?",Long.class,own.path("id").asLong());
        var gate=new java.util.concurrent.CyclicBarrier(2);
        var workers=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Callable<Integer> first=() -> { gate.await(); return write(admin,put("/api/residence-requests/"+requestId+"/review"),Map.of("approved",true)).andReturn().getResponse().getStatus(); };
            java.util.concurrent.Callable<Integer> second=() -> { gate.await(); return write(staff,put("/api/residence-requests/"+requestId+"/review"),Map.of("approved",true)).andReturn().getResponse().getStatus(); };
            var a=workers.submit(first); var b=workers.submit(second);
            assertThat(java.util.List.of(a.get(15,java.util.concurrent.TimeUnit.SECONDS),b.get(15,java.util.concurrent.TimeUnit.SECONDS))).containsExactlyInAnyOrder(200,409);
        } finally { workers.shutdownNow(); }
        assertThat(jdbc.queryForObject("select count(*) from residents where household_id=?",Integer.class,own.path("id").asLong())).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from residence_events where household_id=? and effective_date='2026-11-15'",Integer.class,own.path("id").asLong())).isEqualTo(1);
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
        jdbc.update("update households set move_out_date='2026-11-20' where id=?", own.path("id").asLong());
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
        var memberResult = write(admin, post("/api/residents"), Map.of(
                "householdId", own.path("id").asLong(),
                "fullName", "Child",
                "birthDate", "2010-05-01",
                "gender", "MALE",
                "relationship", "Con",
                "identityNumber", nextIdentity()))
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
        for (String field : new String[]{"fullName", "birthDate", "gender", "identityNumber", "relationship", "active", "householdId", "email"}) {
            write(session, put("/api/household-contacts/members/"+memberId+"/phone"), Map.of("phone", "0900000005", field, "forged"))
                .andExpect(status().isBadRequest());
        }
        write(session, put("/api/household-contacts/members/"+memberId+"/phone"), Map.of("phone", "bad"))
            .andExpect(status().isBadRequest());
        write(session, put("/api/residents/"+memberId), Map.of("fullName", "Forged", "birthDate", "2010-05-01", "gender", "MALE", "relationship", "HEAD", "identityNumber", nextIdentity()))
            .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select phone from residents where id=?", String.class, memberId)).isEqualTo("0900000003");
        assertThat(jdbc.queryForObject("select phone from residents where id=?", String.class, otherId)).isEqualTo("0900000001");
        jdbc.update("update residents set active=false where id=?", memberId);
        write(session, put("/api/household-contacts/members/"+memberId+"/phone"), Map.of("phone", "0900000006"))
            .andExpect(status().isNotFound());
        jdbc.update("update users set active=false, auth_version=auth_version+1 where username=?", prefix+"A");
        mvc.perform(get("/api/household-contacts").session(session)).andExpect(status().isUnauthorized());
    }

    @Test void residentEmailCannotBeSentToMemberApiAndHeadCannotBeAddedTwice() throws Exception {
        var own = intake("A");
        write(admin, post("/api/residents"), Map.of(
                "householdId", own.path("id").asLong(),
                "fullName", "Second head",
                "birthDate", "1991-01-01",
                "gender", "MALE",
                "relationship", "HEAD",
                "identityNumber", nextIdentity()))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("MULTIPLE_HEAD_NOT_ALLOWED"));
        write(admin, post("/api/residents"), Map.of(
                "householdId", own.path("id").asLong(),
                "fullName", "Child",
                "birthDate", "2010-01-01",
                "gender", "MALE",
                "relationship", "Con",
                "identityNumber", nextIdentity(),
                "email", "child@example.test"))
            .andExpect(status().isBadRequest());
    }

    @Test void changingHeadCreatesSeparateAccountAndRevokesOldContactAccess() throws Exception {
        var own = intake("A");
        var oldSession = login(prefix+"A", "abc123");
        var result = write(admin, post("/api/residents"), Map.of(
                "householdId", own.path("id").asLong(),
                "fullName", "New head",
                "birthDate", "1992-01-01",
                "gender", "FEMALE",
                "relationship", "Vợ",
                "phone", "0900000009",
                "identityNumber", nextIdentity()))
            .andExpect(status().isCreated()).andReturn();
        String nextId = mapper.readTree(result.getResponse().getContentAsByteArray()).path("id").asText();
        write(admin, put("/api/households/"+own.path("id").asText()+"/representative"), Map.of(
                "residentId", Long.valueOf(nextId),
                "account", Map.of("username", prefix+"new", "password", "abc123", "email", "new@example.test"),
                "previousHeadMoveOut", false,
                "previousHeadRelationship", "Chồng",
                "effectiveDate", "2026-11-15",
                "reason", "Đổi chủ hộ sang vợ"))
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
        String headIdentity=own.path("representative").path("identityNumber").asText();
        Map<String,Object> data=Map.of("fullName","Approved name","birthDate","1990-01-01","gender","MALE","relationship","HEAD","identityNumber",headIdentity);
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
