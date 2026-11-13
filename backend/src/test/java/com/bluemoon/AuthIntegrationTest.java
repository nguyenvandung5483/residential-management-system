package com.bluemoon;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.http.MediaType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class AuthIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;

    record Token(MockHttpSession session, String header, String value) {}
    Token token(MockHttpSession session) throws Exception {
        var request = get("/api/auth/csrf");
        if (session != null) request.session(session);
        var result = mvc.perform(request).andExpect(status().isOk()).andReturn();
        var body = mapper.readTree(result.getResponse().getContentAsString());
        return new Token((MockHttpSession) result.getRequest().getSession(false), body.get("headerName").asText(), body.get("token").asText());
    }
    MvcResult login(Token token, String username, String password, int status) throws Exception {
        return mvc.perform(post("/api/auth/login").session(token.session()).header(token.header(), token.value())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(java.util.Map.of("username", username, "password", password))))
                .andExpect(status().is(status)).andReturn();
    }

    @Test
    void logoutRequiresCsrfAndInvalidatesSessionAndCookie() throws Exception {
        var token = token(null);
        login(token, "test_admin", "Admin-Test-Only-2026", 200);
        mvc.perform(post("/api/auth/logout").session(token.session())).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        mvc.perform(get("/api/auth/me").session(token.session())).andExpect(status().isOk());
        var fresh = token(token.session());
        var result = mvc.perform(post("/api/auth/logout").session(fresh.session()).header(fresh.header(), fresh.value()))
                .andExpect(status().isNoContent()).andReturn();
        assertThat(fresh.session().isInvalid()).isTrue();
        assertThat(result.getResponse().getCookie("JSESSIONID").getMaxAge()).isZero();
        // Even explicitly resubmitting the old server-side session cannot restore authentication.
        mvc.perform(get("/api/auth/me").session(fresh.session())).andExpect(status().isUnauthorized());
        var anonymous = token(null);
        mvc.perform(post("/api/auth/logout").session(anonymous.session()).header(anonymous.header(), anonymous.value()))
                .andExpect(status().isUnauthorized());
        login(anonymous, "test_admin", "Admin-Test-Only-2026", 200);
    }

    @Test
    void adminAndStaffCanLoginAndReuseSessionWithoutLeakingSecrets() throws Exception {
        for (String role : new String[]{"admin", "staff"}) {
            var token = token(null);
            var result = login(token, "test_" + role, role.equals("admin") ? "Admin-Test-Only-2026" : "Staff-Test-Only-2026", 200);
            assertThat(result.getResponse().getContentAsString()).doesNotContain("password", "authVersion", "$2");
            mvc.perform(get("/api/auth/me").session(token.session())).andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("test_" + role))
                    .andExpect(jsonPath("$.role").value(role.toUpperCase()));
        }
    }

    @Test
    void loginRotatesSessionAndRejectsOldCsrfToken() throws Exception {
        var token = token(null);
        String previousId = token.session().getId();
        login(token, "test_admin", "Admin-Test-Only-2026", 200);
        assertThat(token.session().getId()).isNotEqualTo(previousId);
        var rejected = login(token, "test_admin", "Admin-Test-Only-2026", 403);
        assertThat(rejected.getResponse().getContentAsString()).contains("CSRF_INVALID");
        login(token(token.session()), "test_admin", "Admin-Test-Only-2026", 200);
    }

    @Test
    void missingOrInvalidCsrfCannotLogin() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"test_admin\",\"password\":\"Admin-Test-Only-2026\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        var token = token(null);
        login(new Token(token.session(), token.header(), "invalid"), "test_admin", "Admin-Test-Only-2026", 403);
    }

    @Test
    void unknownAccountAndWrongPasswordHaveIdenticalErrorsAndNoAuthenticatedSession() throws Exception {
        var token = token(null);
        var wrong = mapper.readTree(login(token, "test_admin", "wrong", 401).getResponse().getContentAsString());
        var unknown = mapper.readTree(login(token, "missing_account", "wrong", 401).getResponse().getContentAsString());
        assertThat(wrong.get("code").asText()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(wrong.get("message")).isEqualTo(unknown.get("message"));
        mvc.perform(get("/api/auth/me").session(token.session())).andExpect(status().isUnauthorized());
    }

    @Test
    void validationAndAnonymousMeUseJsonErrors() throws Exception {
        assertThat(new com.bluemoon.modules.auth.controller.AuthController.LoginRequest("private-user", "private-password").toString())
                .doesNotContain("private-user", "private-password");
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        var result = login(token(null), " ", "", 400);
        var body = mapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("code").asText()).isEqualTo("VALIDATION_ERROR");
        assertThat(body.get("fieldErrors").has("username")).isTrue();
        assertThat(body.get("fieldErrors").has("password")).isTrue();
    }

    @Test
    void lockingAccountRejectsLoginAndInvalidatesExistingSession() throws Exception {
        var token = token(null);
        login(token, "test_staff", "Staff-Test-Only-2026", 200);
        try {
            jdbc.update("update users set active=false where username='test_staff'");
            login(token(null), "test_staff", "Staff-Test-Only-2026", 401);
            mvc.perform(get("/api/auth/me").session(token.session())).andExpect(status().isUnauthorized());
            assertThat(token.session().isInvalid()).isTrue();
        } finally { jdbc.update("update users set active=true where username='test_staff'"); }
    }

    @Test
    void authVersionChangeRevokesExistingSession() throws Exception {
        var token = token(null);
        login(token, "test_admin", "Admin-Test-Only-2026", 200);
        long before = jdbc.queryForObject("select auth_version from users where username='test_admin'", Long.class);
        try {
            jdbc.update("update users set auth_version=auth_version+1 where username='test_admin'");
            mvc.perform(get("/api/auth/me").session(token.session())).andExpect(status().isUnauthorized());
            assertThat(token.session().isInvalid()).isTrue();
        } finally { jdbc.update("update users set auth_version=? where username='test_admin'", before); }
    }
}
