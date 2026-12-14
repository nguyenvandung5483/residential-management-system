package com.bluemoon;

import com.bluemoon.modules.user.dto.ChangePasswordRequest;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.modules.user.service.PasswordChangeException;
import com.bluemoon.modules.user.service.PasswordService;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class PasswordIntegrationTest {
    private static final String OLD = "Password-Test-Only-2026";
    private static final String NEW = "  New-Password-2026  ";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired PasswordService passwords;
    @Autowired UserRepository users;
    private String prefix;

    @BeforeEach
    void createIsolatedAccounts() {
        prefix = "pw_" + UUID.randomUUID().toString().replace("-", "");
        for (String role : new String[]{"ADMIN", "STAFF"}) {
            jdbc.update("insert into users (username,password_hash,full_name,role,active,auth_version,created_at,updated_at) "
                    + "values (?,?,?,?,true,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",
                    username(role), encoder.encode(OLD), "Password Test", role);
        }
    }

    @AfterEach
    void removeIsolatedAccounts() {
        jdbc.update("delete from users where username in (?,?)", username("ADMIN"), username("STAFF"));
    }

    private String username(String role) { return prefix + "_" + role; }
    private Map<String, Object> snapshot(String role) {
        return jdbc.queryForMap("select * from users where username=?", username(role));
    }
    private Map<String, String> body(String current, String next, String confirm) {
        return Map.of("currentPassword", current, "newPassword", next, "confirmPassword", confirm);
    }
    private MockHttpSession login(String role, String password, int expectedStatus) throws Exception {
        var csrf = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        var session = (MockHttpSession) csrf.getRequest().getSession();
        var token = mapper.readTree(csrf.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session)
                .header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("username", username(role), "password", password))))
                .andExpect(status().is(expectedStatus));
        return session;
    }
    private ResultActions change(MockHttpSession session, Map<String, ?> body) throws Exception {
        var csrf = mvc.perform(get("/api/auth/csrf").session(session)).andExpect(status().isOk()).andReturn();
        var token = mapper.readTree(csrf.getResponse().getContentAsString());
        return mvc.perform(post("/api/auth/change-password").session(session)
                .header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)));
    }

    @Test
    void bothRolesChangeOnlyOwnHashRevokeEveryOldSessionAndMustLoginAgain() throws Exception {
        for (String role : new String[]{"ADMIN", "STAFF"}) {
            var before = snapshot(role);
            String otherRole = role.equals("ADMIN") ? "STAFF" : "ADMIN";
            var otherBefore = snapshot(otherRole);
            var current = login(role, OLD, 200);
            var secondBrowser = login(role, OLD, 200);
            var otherAccount = login(otherRole, role.equals("ADMIN") ? OLD : NEW, 200);
            change(current, body(OLD, NEW, NEW)).andExpect(status().isNoContent())
                    .andExpect(cookie().maxAge("JSESSIONID", 0)).andExpect(content().string(""));
            assertThat(current.isInvalid()).isTrue();
            var after = snapshot(role);
            assertThat(encoder.matches(NEW, (String) after.get("password_hash"))).isTrue();
            assertThat(after.get("password_hash")).isNotEqualTo(NEW).isNotEqualTo(before.get("password_hash"));
            assertThat(((Number) after.get("auth_version")).longValue())
                    .isEqualTo(((Number) before.get("auth_version")).longValue() + 1);
            for (String field : new String[]{"id", "username", "full_name", "role", "active", "email", "phone", "created_at"}) {
                assertThat(after.get(field)).as(field).isEqualTo(before.get(field));
            }
            mvc.perform(get("/api/users/me").session(secondBrowser)).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
            assertThat(secondBrowser.isInvalid()).isTrue();
            mvc.perform(get("/api/auth/me").session(otherAccount)).andExpect(status().isOk());
            assertThat(snapshot(otherRole)).isEqualTo(otherBefore);
            login(role, OLD, 401);
            login(role, NEW.trim(), 401);
            var fresh = login(role, NEW, 200);
            mvc.perform(get("/api/users/me").session(fresh)).andExpect(status().isOk());
        }
    }

    @Test
    void wrongCurrentPasswordReturnsFieldErrorWithoutChangingAccountOrSession() throws Exception {
        var session = login("STAFF", OLD, 200);
        var before = snapshot("STAFF");
        change(session, body("Incorrect-password", NEW, NEW)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CURRENT_PASSWORD_INVALID"))
                .andExpect(jsonPath("$.fieldErrors.currentPassword").isString());
        assertThat(snapshot("STAFF")).isEqualTo(before);
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
    }

    @Test
    void sixCharacterPasswordCanBeSetAndUsedToLogin() throws Exception {
        var session = login("STAFF", OLD, 200);
        change(session, body(OLD, "abc123", "abc123")).andExpect(status().isNoContent());
        login("STAFF", "abc123", 200);
        login("STAFF", OLD, 401);
    }

    @Test
    void invalidPasswordsAreRejectedWithoutPartialWrites() throws Exception {
        var session = login("STAFF", OLD, 200);
        var before = snapshot("STAFF");
        for (Map<String, String> invalid : java.util.List.of(body(OLD, NEW, "Does-not-match"), body(OLD, OLD, OLD),
                body(OLD, "short", "short"), body(OLD, " ".repeat(12), " ".repeat(12)),
                body(OLD, "a".repeat(73), "a".repeat(73)), body(OLD, "ệ".repeat(25), "ệ".repeat(25)),
                body("ệ".repeat(25), NEW, NEW), body("", NEW, NEW), Map.<String, String>of())) {
            change(session, invalid).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
            assertThat(snapshot("STAFF")).isEqualTo(before);
        }
    }

    @Test
    void bcryptBoundaryAcceptsExactly72Utf8Bytes() throws Exception {
        var session = login("STAFF", OLD, 200);
        String boundary = "ệ".repeat(24);
        change(session, body(OLD, boundary, boundary)).andExpect(status().isNoContent());
        login("STAFF", boundary, 200);
    }

    @Test
    void additionalFieldsCannotSelectAnotherAccountOrChangePrivileges() throws Exception {
        var session = login("STAFF", OLD, 200);
        var before = snapshot("STAFF");
        var adminBefore = snapshot("ADMIN");
        for (String field : new String[]{"id", "username", "role", "active", "passwordHash", "authVersion"}) {
            var request = new HashMap<String, Object>(body(OLD, NEW, NEW));
            request.put(field, "unexpected");
            change(session, request).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
            assertThat(snapshot("STAFF")).isEqualTo(before);
            assertThat(snapshot("ADMIN")).isEqualTo(adminBefore);
        }
    }

    @Test
    void changeRequiresAuthenticatedSessionAndCsrf() throws Exception {
        var before = snapshot("STAFF");
        var session = login("STAFF", OLD, 200);
        mvc.perform(post("/api/auth/change-password").session(session)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body(OLD, NEW, NEW))))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        var anonymous = mvc.perform(get("/api/auth/csrf")).andReturn();
        change((MockHttpSession) anonymous.getRequest().getSession(), body(OLD, NEW, NEW))
                .andExpect(status().isUnauthorized());
        assertThat(snapshot("STAFF")).isEqualTo(before);
    }

    @Test
    void staleSessionCannotWriteWithPreviouslyValidCsrfToken() throws Exception {
        var current = login("STAFF", OLD, 200);
        var stale = login("STAFF", OLD, 200);
        var csrf = mvc.perform(get("/api/auth/csrf").session(stale)).andReturn();
        var token = mapper.readTree(csrf.getResponse().getContentAsString());
        change(current, body(OLD, NEW, NEW)).andExpect(status().isNoContent());
        var after = snapshot("STAFF");
        mvc.perform(post("/api/auth/change-password").session(stale)
                .header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body(OLD, "Blocked-password", "Blocked-password"))))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        assertThat(stale.isInvalid()).isTrue();
        assertThat(snapshot("STAFF")).isEqualTo(after);
    }

    @Test
    void identityRevokedBeforeServiceWriteCannotChangePassword() {
        var identity = SessionUser.from(users.findByUsername(username("STAFF")).orElseThrow());
        jdbc.update("update users set auth_version=auth_version+1 where username=?", username("STAFF"));
        var before = snapshot("STAFF");
        assertThatThrownBy(() -> passwords.change(identity, new ChangePasswordRequest(OLD, NEW, NEW)))
                .isInstanceOfSatisfying(PasswordChangeException.class, error -> assertThat(error.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThat(snapshot("STAFF")).isEqualTo(before);
    }

    @Test
    void concurrentChangesFromSameVersionHaveExactlyOneWinner() throws Exception {
        var identity = SessionUser.from(users.findByUsername(username("STAFF")).orElseThrow());
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var tasks = java.util.stream.Stream.of("Concurrent-password-A", "Concurrent-password-B")
                    .map(next -> executor.submit(() -> {
                        ready.countDown();
                        if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
                        try {
                            passwords.change(identity, new ChangePasswordRequest(OLD, next, next));
                            return next;
                        } catch (PasswordChangeException error) {
                            assertThat(error.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
                            return "REVOKED";
                        }
                    })).toList();
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            var outcomes = java.util.List.of(tasks.get(0).get(15, TimeUnit.SECONDS), tasks.get(1).get(15, TimeUnit.SECONDS));
            assertThat(outcomes.stream().filter("REVOKED"::equals).count()).isEqualTo(1);
            String winner = outcomes.stream().filter(value -> !value.equals("REVOKED")).findFirst().orElseThrow();
            var after = snapshot("STAFF");
            assertThat(((Number) after.get("auth_version")).longValue()).isEqualTo(identity.authVersion() + 1);
            assertThat(encoder.matches(winner, (String) after.get("password_hash"))).isTrue();
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }
}
