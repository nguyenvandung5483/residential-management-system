package com.bluemoon;

import com.bluemoon.modules.user.dto.*;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.modules.user.service.UserManagementException;
import com.bluemoon.modules.user.service.UserManagementService;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class UserManagementIntegrationTest {
    private static final String PASSWORD = "Account-Test-Only-2026";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired UserManagementService service;
    @Autowired UserRepository users;
    private String prefix;

    @BeforeEach
    void setup() {
        prefix = "um_" + UUID.randomUUID().toString().replace("-", "");
        insert("admin", "ADMIN");
        insert("staff", "STAFF");
    }
    @AfterEach
    void cleanup() { jdbc.update("delete from users where username like ?", prefix + "%"); }
    private String name(String suffix) { return prefix + "_" + suffix; }
    private void insert(String suffix, String role) {
        jdbc.update("insert into users (username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values (?,?,?,?,true,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",
                name(suffix), encoder.encode(PASSWORD), "User " + suffix, role);
    }
    private Long id(String suffix) { return jdbc.queryForObject("select id from users where username=?", Long.class, name(suffix)); }
    private Map<String, Object> snapshot(String suffix) { return jdbc.queryForMap("select * from users where username=?", name(suffix)); }
    private SessionUser identity(String suffix) { return SessionUser.from(users.findByUsername(name(suffix)).orElseThrow()); }
    private MockHttpSession login(String suffix) throws Exception { return loginName(name(suffix), PASSWORD, 200); }
    private MockHttpSession loginName(String username, String password, int expected) throws Exception {
        var token = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) token.getRequest().getSession();
        var csrf = mapper.readTree(token.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session).header(csrf.get("headerName").asText(), csrf.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().is(expected));
        return session;
    }
    private ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, Object body) throws Exception {
        var token = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        var csrf = mapper.readTree(token.getResponse().getContentAsString());
        return mvc.perform(request.session(session).header(csrf.get("headerName").asText(), csrf.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)));
    }
    private Map<String, Object> createBody(String suffix) {
        return new HashMap<>(Map.of("username", name(suffix), "fullName", "  New Staff  ", "password", PASSWORD));
    }

    @Test
    void staffCannotManageStaffOrAdminButCanListResidentsAndUseOwnProfile() throws Exception {
        var staff = login("staff");
        var before = snapshot("admin");
        mvc.perform(get("/api/users").session(staff)).andExpect(status().isOk());
        write(staff, post("/api/users"), createBody("blocked")).andExpect(status().isForbidden());
        write(staff, put("/api/users/" + id("admin")), Map.of("fullName", "Blocked")).andExpect(status().isForbidden());
        write(staff, patch("/api/users/" + id("admin") + "/role"), Map.of("role", "STAFF")).andExpect(status().isForbidden());
        write(staff, patch("/api/users/" + id("admin") + "/status"), Map.of("active", false)).andExpect(status().isForbidden());
        mvc.perform(get("/api/users/me").session(staff)).andExpect(status().isOk());
        write(staff, put("/api/users/me"), Map.of("fullName", "Own profile")).andExpect(status().isOk());
        assertThat(snapshot("admin")).isEqualTo(before);
        assertThat(users.existsByUsername(name("blocked"))).isFalse();
    }

    @Test
    void anonymousAndMissingCsrfRequestsCannotManageAccounts() throws Exception {
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        var token = mvc.perform(get("/api/auth/csrf")).andReturn();
        write((MockHttpSession) token.getRequest().getSession(), post("/api/users"), createBody("blocked"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/users").session(login("admin")).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(createBody("blocked")))).andExpect(status().isForbidden());
        assertThat(users.existsByUsername(name("blocked"))).isFalse();
    }

    @Test
    void listFiltersPaginatesAndDoesNotExposeSecurityFields() throws Exception {
        var admin = login("admin");
        String json = mvc.perform(get("/api/users").session(admin).param("q", prefix).param("size", "1").param("sort", "username,asc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2)).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].username").value(name("admin"))).andExpect(jsonPath("$.items[0].id").isString())
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain("password", "authVersion", "$2");
        mvc.perform(get("/api/users").session(admin).param("q", prefix).param("page", "1").param("size", "1").param("sort", "username,asc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].username").value(name("staff")));
        mvc.perform(get("/api/users").session(admin).param("q", prefix).param("role", "STAFF").param("status", "ACTIVE"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/users").session(admin).param("q", prefix).param("status", "INACTIVE"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0));
        mvc.perform(get("/api/users").session(admin).param("q", "%"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/users").session(admin).param("q", "User staff").param("role", "STAFF"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].username").value(name("staff")));
    }

    @Test
    void invalidFiltersSortAndIdentifiersReturn400() throws Exception {
        var admin = login("admin");
        for (var entry : Map.of("page", "-1", "size", "101", "sort", "passwordHash,asc", "role", "UNKNOWN", "status", "WRONG", "q", "q".repeat(121)).entrySet()) {
            mvc.perform(get("/api/users").session(admin).param(entry.getKey(), entry.getValue())).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/users").session(admin).param("page", "bad")).andExpect(status().isBadRequest());
        write(admin, patch("/api/users/not-an-id/status"), Map.of("active", false)).andExpect(status().isBadRequest());
    }

    @Test
    void createDefaultsToStaffStoresBcryptAndNewAccountCanLogin() throws Exception {
        var result = write(login("admin"), post("/api/users"), createBody("new"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("STAFF"))
                .andExpect(jsonPath("$.fullName").value("New Staff")).andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.id").isString()).andReturn();
        assertThat(result.getResponse().getContentAsString()).doesNotContain("password", "authVersion", "$2");
        assertThat(encoder.matches(PASSWORD, (String) snapshot("new").get("password_hash"))).isTrue();
        var session = login("new");
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("STAFF"));
    }

    @Test
    void ownerCannotBeCreatedOrAssignedThroughManagementApi() throws Exception {
        var admin = login("admin");
        var body = createBody("legacy");
        body.put("role", "OWNER");
        write(admin, post("/api/users"), body).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from users where username=?", Integer.class, name("legacy"))).isZero();
        var before = snapshot("staff");
        write(admin, patch("/api/users/" + id("staff") + "/role"), Map.of("role", "OWNER"))
                .andExpect(status().isBadRequest());
        assertThat(snapshot("staff")).isEqualTo(before);
    }

    @Test
    void staffOnlyManagesResidentAccountsAndCannotChangePermissions() throws Exception {
        var staff = login("staff");
        var body = createBody("resident");
        body.put("role", "RESIDENT");
        body.put("password", "abc123");
        write(staff, post("/api/users"), body).andExpect(status().isForbidden());
        assertThat(users.existsByUsername(name("resident"))).isFalse();
        // Simulate a legacy unlinked resident; never create it through the management API.
        insert("resident", "RESIDENT");
        Long residentId = id("resident");
        mvc.perform(get("/api/users").session(staff).param("q", prefix))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].role").value("RESIDENT"));
        for (String role : new String[]{"ADMIN", "STAFF"}) {
            mvc.perform(get("/api/users").session(staff).param("role", role)).andExpect(status().isForbidden());
            body.put("role", role);
            write(staff, post("/api/users"), body).andExpect(status().isForbidden());
        }
        write(staff, put("/api/users/" + residentId), Map.of("fullName", "User resident", "email", "resident@example.test"))
                .andExpect(status().isOk());
        write(staff, put("/api/users/" + residentId), Map.of("fullName", "Forged Name"))
                .andExpect(status().isBadRequest());
        write(staff, patch("/api/users/" + residentId + "/role"), Map.of("role", "ADMIN"))
                .andExpect(status().isForbidden());
        write(staff, patch("/api/users/" + residentId + "/status"), Map.of("active", false))
                .andExpect(status().isOk());
        write(staff, patch("/api/users/" + residentId + "/status"), Map.of("active", true))
                .andExpect(status().isOk());
        var resident = login("resident");
        mvc.perform(get("/api/users").session(resident)).andExpect(status().isForbidden());
        assertThat(java.util.Arrays.stream(Role.values()).map(Enum::name).toList())
                .containsExactly("ADMIN", "STAFF", "RESIDENT");
        assertThatThrownBy(() -> jdbc.update("update users set role='OWNER' where id=?", residentId))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    @Test
    void managementCreationRejectsResidentAndServiceAlsoChecksRolesAndCaller() throws Exception {
        var admin = login("admin");
        var body = createBody("blocked_resident");
        body.put("role", "RESIDENT");
        write(admin, post("/api/users"), body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.role").exists());
        assertThatThrownBy(() -> service.create(identity("admin"),
                new CreateUserRequest(name("blocked_resident"), PASSWORD, "Blocked", Role.RESIDENT)))
                .isInstanceOfSatisfying(UserManagementException.class, error -> {
                    assertThat(error.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(error.fields()).containsKey("role");
                });
        for (Role role : new Role[]{Role.ADMIN, Role.STAFF, Role.RESIDENT}) {
            body.put("role", role.name());
            write(login("staff"), post("/api/users"), body).andExpect(status().isForbidden());
            assertThatThrownBy(() -> service.create(identity("staff"),
                    new CreateUserRequest(name("blocked_resident"), PASSWORD, "Blocked", role)))
                    .isInstanceOfSatisfying(UserManagementException.class, error -> assertThat(error.status()).isEqualTo(HttpStatus.FORBIDDEN));
        }
        assertThat(users.existsByUsername(name("blocked_resident"))).isFalse();
    }

    @Test
    void residentRoleCannotBeAssignedOrChangedEvenForUnlinkedLegacyAccount() throws Exception {
        insert("legacy", "RESIDENT");
        var admin = login("admin");
        var legacy = login("legacy");
        var before = snapshot("legacy");
        for (String role : new String[]{"ADMIN", "STAFF"}) {
            write(admin, patch("/api/users/" + id("legacy") + "/role"), Map.of("role", role))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RESIDENT_ROLE_IMMUTABLE"));
        }
        var staffBefore = snapshot("staff");
        var adminBefore = snapshot("admin");
        for (String target : new String[]{"staff", "admin", "legacy"}) {
            write(admin, patch("/api/users/" + id(target) + "/role"), Map.of("role", "RESIDENT"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.role").exists());
            assertThatThrownBy(() -> service.changeRole(identity("admin"), id(target), Role.RESIDENT))
                    .isInstanceOfSatisfying(UserManagementException.class, error -> assertThat(error.status()).isEqualTo(HttpStatus.BAD_REQUEST));
        }
        assertThat(snapshot("legacy")).isEqualTo(before);
        assertThat(snapshot("staff")).isEqualTo(staffBefore);
        assertThat(snapshot("admin")).isEqualTo(adminBefore);
        mvc.perform(get("/api/auth/me").session(legacy)).andExpect(status().isOk());
        mvc.perform(get("/api/users").session(admin).param("q", name("legacy")).param("role", "RESIDENT"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].residing").value(false));
    }

    @Test
    void adminCreationAndCaseInsensitiveDuplicateAreHandled() throws Exception {
        var admin = login("admin");
        var body = createBody("new");
        body.put("role", "ADMIN");
        write(admin, post("/api/users"), body).andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("ADMIN"));
        body.put("username", name("new").toUpperCase(Locale.ROOT));
        write(admin, post("/api/users"), body).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
        assertThat(jdbc.queryForObject("select count(*) from users where username=?", Long.class, name("new"))).isEqualTo(1);
    }

    @Test
    void invalidAndInjectedCreationPayloadsAreRejected() throws Exception {
        var admin = login("admin");
        for (var entry : Map.of("username", "bad username", "fullName", " ", "password", "short").entrySet()) {
            var body = createBody("invalid"); body.put(entry.getKey(), entry.getValue());
            write(admin, post("/api/users"), body).andExpect(status().isBadRequest());
        }
        var body = createBody("invalid"); body.put("password", "ệ".repeat(25));
        write(admin, post("/api/users"), body).andExpect(status().isBadRequest());
        for (String field : new String[]{"id", "active", "authVersion", "passwordHash"}) {
            body = createBody("invalid"); body.put(field, "unexpected");
            write(admin, post("/api/users"), body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
        assertThat(users.existsByUsername(name("invalid"))).isFalse();
    }

    @Test
    void editingContactDoesNotChangeSecurityOrInvalidateSessions() throws Exception {
        var admin = login("admin");
        var staff = login("staff");
        var before = snapshot("staff");
        write(admin, put("/api/users/" + id("staff")), Map.of("fullName", "  Updated User  ", "email", " staff@example.test ", "phone", " +84901234567 "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("Updated User"))
                .andExpect(jsonPath("$.email").value("staff@example.test"));
        var after = snapshot("staff");
        for (String field : new String[]{"id", "username", "password_hash", "role", "active", "auth_version", "created_at"}) {
            assertThat(after.get(field)).as(field).isEqualTo(before.get(field));
        }
        mvc.perform(get("/api/auth/me").session(staff)).andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("Updated User"));
        write(admin, put("/api/users/" + id("staff")), Map.of("fullName", "Updated User", "email", "", "phone", ""))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").isEmpty()).andExpect(jsonPath("$.phone").isEmpty());
    }

    @Test
    void roleChangesRevokeOldSessionsAndApplyNewPermissions() throws Exception {
        var admin = login("admin");
        var oldStaff = login("staff");
        write(admin, patch("/api/users/" + id("staff") + "/role"), Map.of("role", "ADMIN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
        assertThat(((Number) snapshot("staff").get("auth_version")).longValue()).isEqualTo(1);
        mvc.perform(get("/api/users/me").session(oldStaff)).andExpect(status().isUnauthorized());
        var promoted = login("staff");
        mvc.perform(get("/api/users").session(promoted)).andExpect(status().isOk());
        write(admin, patch("/api/users/" + id("staff") + "/role"), Map.of("role", "STAFF")).andExpect(status().isOk());
        mvc.perform(get("/api/users").session(promoted)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users").session(login("staff"))).andExpect(status().isOk());
        mvc.perform(get("/api/users").session(admin)).andExpect(status().isOk());
    }

    @Test
    void lockingAndUnlockingRevokeSessionsAndControlLogin() throws Exception {
        var admin = login("admin");
        var old = login("staff");
        write(admin, patch("/api/users/" + id("staff") + "/status"), Map.of("active", false))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        loginName(name("staff"), PASSWORD, 401);
        write(admin, patch("/api/users/" + id("staff") + "/status"), Map.of("active", true)).andExpect(status().isOk());
        // Even an old session which was not used while locked must stay revoked after unlock.
        mvc.perform(get("/api/users/me").session(old)).andExpect(status().isUnauthorized());
        login("staff");
        assertThat(((Number) snapshot("staff").get("auth_version")).longValue()).isEqualTo(2);
    }

    @Test
    void noOpChangesDoNotRevokeSessions() throws Exception {
        var admin = login("admin");
        var before = snapshot("staff");
        write(admin, patch("/api/users/" + id("staff") + "/role"), Map.of("role", "STAFF")).andExpect(status().isOk());
        write(admin, patch("/api/users/" + id("staff") + "/status"), Map.of("active", true)).andExpect(status().isOk());
        assertThat(snapshot("staff")).isEqualTo(before);
    }

    @Test
    void invalidUpdatesAndMissingTargetsDoNotWritePartialChanges() throws Exception {
        var admin = login("admin");
        var before = snapshot("staff");
        write(admin, put("/api/users/" + id("staff")), Map.of("fullName", "Changed", "role", "ADMIN"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        write(admin, put("/api/users/" + id("staff")), Map.of("fullName", "Changed", "email", "bad"))
                .andExpect(status().isBadRequest());
        write(admin, patch("/api/users/" + id("staff") + "/role"), Map.of()).andExpect(status().isBadRequest());
        write(admin, patch("/api/users/" + id("staff") + "/status"), Map.of("active", false, "role", "ADMIN"))
                .andExpect(status().isBadRequest());
        write(admin, patch("/api/users/9223372036854775807/status"), Map.of("active", false))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        assertThat(snapshot("staff")).isEqualTo(before);
    }

    @Test
    void revokedCallerCannotFinishAnAlreadyStartedManagementWrite() {
        var actor = identity("admin");
        jdbc.update("update users set auth_version=auth_version+1 where username=?", name("admin"));
        var before = snapshot("staff");
        assertThatThrownBy(() -> service.changeStatus(actor, id("staff"), false))
                .isInstanceOfSatisfying(UserManagementException.class, error -> assertThat(error.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThat(snapshot("staff")).isEqualTo(before);
    }

    private List<Long> disableOtherAdmins() {
        var ids = jdbc.queryForList("select id from users where role='ADMIN' and active=true and username not like ?", Long.class, prefix + "%");
        for (Long id : ids) jdbc.update("update users set active=false where id=?", id);
        return ids;
    }
    private void restoreAdmins(List<Long> ids) { for (Long id : ids) jdbc.update("update users set active=true where id=?", id); }

    @Test
    void lastActiveAdminCannotBeLockedOrDemoted() throws Exception {
        var others = disableOtherAdmins();
        try {
            var admin = login("admin");
            var before = snapshot("admin");
            write(admin, patch("/api/users/" + id("admin") + "/role"), Map.of("role", "STAFF"))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LAST_ACTIVE_ADMIN"));
            write(admin, patch("/api/users/" + id("admin") + "/status"), Map.of("active", false))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LAST_ACTIVE_ADMIN"));
            assertThat(snapshot("admin")).isEqualTo(before);
        } finally { restoreAdmins(others); }
    }

    @Test
    void concurrentSelfDemotionsOrLocksPreserveOneActiveAdmin() throws Exception {
        insert("second", "ADMIN");
        var others = disableOtherAdmins();
        try {
            for (boolean lock : new boolean[]{false, true}) {
                jdbc.update("update users set role='ADMIN',active=true where username in (?,?)", name("admin"), name("second"));
                var first = identity("admin");
                var second = identity("second");
                var ready = new CountDownLatch(2);
                var start = new CountDownLatch(1);
                var executor = Executors.newFixedThreadPool(2);
                try {
                    var tasks = java.util.stream.Stream.of(first, second).map(actor -> executor.submit(() -> {
                        ready.countDown();
                        if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
                        try {
                            if (lock) service.changeStatus(actor, actor.id(), false);
                            else service.changeRole(actor, actor.id(), Role.STAFF);
                            return "SUCCESS";
                        } catch (UserManagementException error) { return error.code(); }
                    })).toList();
                    assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
                    start.countDown();
                    assertThat(List.of(tasks.get(0).get(15, TimeUnit.SECONDS), tasks.get(1).get(15, TimeUnit.SECONDS)))
                            .containsExactlyInAnyOrder("SUCCESS", "LAST_ACTIVE_ADMIN");
                    assertThat(users.countByRoleAndActiveTrue(Role.ADMIN)).isEqualTo(1);
                } finally {
                    start.countDown(); executor.shutdownNow();
                    assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
                }
            }
        } finally { restoreAdmins(others); }
    }

    @Test
    void concurrentDuplicateCreationHasExactlyOneAccount() throws Exception {
        var actor = identity("admin");
        var executor = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            var tasks = java.util.stream.IntStream.range(0, 2).mapToObj(index -> executor.submit(() -> {
                if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
                try { service.create(actor, new CreateUserRequest(name("same"), PASSWORD, "New Staff", Role.STAFF)); return "SUCCESS"; }
                catch (UserManagementException error) { return error.code(); }
            })).toList();
            start.countDown();
            assertThat(List.of(tasks.get(0).get(15, TimeUnit.SECONDS), tasks.get(1).get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder("SUCCESS", "USERNAME_TAKEN");
            assertThat(jdbc.queryForObject("select count(*) from users where username=?", Long.class, name("same"))).isEqualTo(1);
        } finally {
            start.countDown(); executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }
}
