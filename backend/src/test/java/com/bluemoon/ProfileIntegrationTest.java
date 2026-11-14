package com.bluemoon;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.Map;
import java.util.HashMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class ProfileIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.bluemoon.modules.user.service.ProfileService profiles;
    @Autowired com.bluemoon.modules.user.repository.UserRepository users;

    ResultActions update(MockHttpSession session, Map<String, ?> body) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf").session(session)).andExpect(status().isOk()).andReturn();
        var token = mapper.readTree(result.getResponse().getContentAsString());
        return mvc.perform(put("/api/users/me").session(session).header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)));
    }

    Map<String, Object> snapshot(String username) {
        return jdbc.queryForMap("select * from users where username=?", username);
    }

    void restore(String username, Map<String, Object> before) {
        jdbc.update("update users set full_name=?, email=?, phone=?, updated_at=?, auth_version=? where username=?",
                before.get("full_name"), before.get("email"), before.get("phone"), before.get("updated_at"), before.get("auth_version"), username);
    }

    @Test
    void bothRolesCanUpdateOwnContactWithoutChangingSecurityFieldsOrOtherUsers() throws Exception {
        for (String role : new String[]{"admin", "staff"}) {
            String username = "test_" + role;
            var before = snapshot(username);
            String other = role.equals("admin") ? "test_staff" : "test_admin";
            var otherBefore = snapshot(other);
            var session = login(role);
            try {
                update(session, Map.of("fullName", "  Nguyễn Hồ Sơ  ", "email", "  profile@example.test  ", "phone", " +84901234567 "))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("Nguyễn Hồ Sơ"))
                        .andExpect(jsonPath("$.email").value("profile@example.test")).andExpect(jsonPath("$.phone").value("+84901234567"));
                var after = snapshot(username);
                assertThat(after.get("full_name")).isEqualTo("Nguyễn Hồ Sơ");
                for (String field : new String[]{"id", "username", "role", "active", "password_hash", "auth_version", "created_at"}) {
                    assertThat(after.get(field)).as(field).isEqualTo(before.get(field));
                }
                assertThat(snapshot(other)).isEqualTo(otherBefore);
                mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk())
                        .andExpect(jsonPath("$.fullName").value("Nguyễn Hồ Sơ"));
            } finally { restore(username, before); }
        }
    }

    @Test
    void emptyOptionalContactCanBeClearedToNull() throws Exception {
        var before = snapshot("test_staff");
        var session = login("staff");
        try {
            update(session, Map.of("fullName", "Nhân viên", "email", " ", "phone", ""))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.email").isEmpty()).andExpect(jsonPath("$.phone").isEmpty());
            assertThat(snapshot("test_staff").get("email")).isNull();
            assertThat(snapshot("test_staff").get("phone")).isNull();
            var body = new HashMap<String, Object>();
            body.put("fullName", "Nhân viên"); body.put("email", null); body.put("phone", null);
            update(session, body).andExpect(status().isOk());
        } finally { restore("test_staff", before); }
    }

    @Test
    void invalidProfileReturnsFieldErrorsAndDoesNotWritePartialChanges() throws Exception {
        var session = login("staff");
        var before = snapshot("test_staff");
        for (var entry : Map.of("fullName", " ", "email", "bad-email", "phone", "123abc").entrySet()) {
            var body = new HashMap<String, Object>(Map.of("fullName", "Valid Name", "email", "profile@example.test", "phone", "+84901234567"));
            body.put(entry.getKey(), entry.getValue());
            update(session, body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.fieldErrors." + entry.getKey()).isString());
            assertThat(snapshot("test_staff")).isEqualTo(before);
        }
        update(session, Map.of("fullName", "A".repeat(121))).andExpect(status().isBadRequest());
        update(session, Map.of("email", "profile@example.test")).andExpect(status().isBadRequest());
        assertThat(snapshot("test_staff")).isEqualTo(before);
    }

    @Test
    void additionalFieldsCannotEscalatePrivilegesOrSelectAnotherAccount() throws Exception {
        var session = login("staff");
        var before = snapshot("test_staff");
        var adminBefore = snapshot("test_admin");
        for (String field : new String[]{"id", "username", "role", "active", "passwordHash", "password", "authVersion", "unknown"}) {
            var body = new HashMap<String, Object>(Map.of("fullName", "Must Not Be Written"));
            body.put(field, field.equals("role") ? "ADMIN" : field.equals("active") ? false : "unexpected");
            update(session, body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
            assertThat(snapshot("test_staff")).isEqualTo(before);
            assertThat(snapshot("test_admin")).isEqualTo(adminBefore);
        }
    }

    @Test
    void updatingRequiresAuthenticatedSessionAndRealCsrf() throws Exception {
        var session = login("staff");
        var before = snapshot("test_staff");
        mvc.perform(put("/api/users/me").session(session).contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Blocked\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        assertThat(snapshot("test_staff")).isEqualTo(before);
        var anonymousToken = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        update((MockHttpSession) anonymousToken.getRequest().getSession(), Map.of("fullName", "Blocked"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accountVersionChangedBeforeWriteCannotBeOverwrittenByOldProfileRequest() {
        var before = snapshot("test_staff");
        var identity = com.bluemoon.security.SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        try {
            jdbc.update("update users set auth_version=auth_version+1 where username='test_staff'");
            assertThat(profiles.updateOwnProfile(identity, new com.bluemoon.modules.user.dto.UpdateProfileRequest("Blocked", null, null))).isEmpty();
            assertThat(snapshot("test_staff").get("full_name")).isEqualTo(before.get("full_name"));
        } finally { restore("test_staff", before); }
    }

    MockHttpSession login(String role) throws Exception {
        var csrf = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        var session = (MockHttpSession) csrf.getRequest().getSession();
        var token = mapper.readTree(csrf.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session).header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(java.util.Map.of(
                        "username", "test_" + role, "password", role.equals("admin") ? "Admin-Test-Only-2026" : "Staff-Test-Only-2026"))))
                .andExpect(status().isOk());
        return session;
    }

    @Test
    void anonymousCannotReadProfile() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void bothRolesReadOnlyTheirOwnProfileWithoutSecrets() throws Exception {
        for (String role : new String[]{"admin", "staff"}) {
            String json = mvc.perform(get("/api/users/me").session(login(role))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").isString()).andExpect(jsonPath("$.username").value("test_" + role))
                    .andExpect(jsonPath("$.role").value(role.toUpperCase())).andExpect(jsonPath("$.fullName").isString())
                    .andExpect(jsonPath("$.createdAt").isString()).andExpect(jsonPath("$.updatedAt").isString())
                    .andReturn().getResponse().getContentAsString();
            assertThat(json).doesNotContain("password", "$2", "authVersion", "auth_version", "active");
            assertThat(mapper.readTree(json).has("email")).isTrue();
            assertThat(mapper.readTree(json).has("phone")).isTrue();
        }
    }

    @Test
    void userIdQueryCannotSelectAnotherAccount() throws Exception {
        Long staffId = jdbc.queryForObject("select id from users where username='test_staff'", Long.class);
        mvc.perform(get("/api/users/me").param("id", staffId.toString()).param("username", "test_staff").session(login("admin")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("test_admin"));
    }

    @Test
    void profileReadsStoredContactAndSupportsMissingContact() throws Exception {
        var before = jdbc.queryForMap("select email, phone from users where username='test_staff'");
        var session = login("staff");
        try {
            jdbc.update("update users set email=?, phone=? where username='test_staff'", "staff@example.test", "+84901234567");
            mvc.perform(get("/api/users/me").session(session)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("staff@example.test")).andExpect(jsonPath("$.phone").value("+84901234567"));
            jdbc.update("update users set email=null, phone=null where username='test_staff'");
            var result = mvc.perform(get("/api/users/me").session(session)).andExpect(status().isOk()).andReturn();
            var body = mapper.readTree(result.getResponse().getContentAsString());
            assertThat(body.get("email").isNull()).isTrue();
            assertThat(body.get("phone").isNull()).isTrue();
        } finally { jdbc.update("update users set email=?, phone=? where username='test_staff'", before.get("email"), before.get("phone")); }
    }
}
