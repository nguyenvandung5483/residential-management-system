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
    @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;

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

    @Test void residentCanLoginWithTrimmedUsernameAndUntrimmedPassword() throws Exception {
        String username = "p2_" + java.util.UUID.randomUUID().toString().replace("-", "");
        String password = " Resident-Test-2026 ";
        jdbc.update("insert into users(username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values(?,?,?,'RESIDENT',true,0,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",
                username, encoder.encode(password), "Resident auth test");
        try {
            var token = token(null);
            var result = login(token,"  "+username+"  ",password,200);
            var user = mapper.readTree(result.getResponse().getContentAsString());
            assertThat(user.get("role").asText()).isEqualTo("RESIDENT");
            assertThat(result.getResponse().getContentAsString()).doesNotContain("password", "authVersion", "$2");
            mvc.perform(get("/api/auth/me").session(token.session())).andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value(username));
            login(token(null),username,password.trim(),401);
        } finally { jdbc.update("delete from users where username=?",username); }
    }

    @Test void loginRejectsIdentityAndRoleFieldsInsteadOfTrustingClientPayload() throws Exception {
        for (String field : new String[]{"role", "userId", "active"}) {
            var token=token(null);
            var body=new java.util.HashMap<String,Object>();
            body.put("username","test_staff");body.put("password","Staff-Test-Only-2026");body.put(field,"ADMIN");
            mvc.perform(post("/api/auth/login").session(token.session()).header(token.header(),token.value())
                    .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
            mvc.perform(get("/api/auth/me").session(token.session())).andExpect(status().isUnauthorized());
        }
    }

    @Test void revokedSessionWriteReturnsUnauthenticatedBeforeCsrfAndClearsCookie() throws Exception {
        var token=token(null);login(token,"test_staff","Staff-Test-Only-2026",200);
        var csrf=token(token.session());
        var before=jdbc.queryForMap("select active,auth_version,full_name from users where username='test_staff'");
        try {
            jdbc.update("update users set active=false,auth_version=auth_version+1 where username='test_staff'");
            mvc.perform(put("/api/users/me").session(csrf.session()).header(csrf.header(),csrf.value())
                    .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Must not be saved\"}"))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                    .andExpect(cookie().maxAge("JSESSIONID",0));
            assertThat(csrf.session().isInvalid()).isTrue();
            assertThat(jdbc.queryForObject("select full_name from users where username='test_staff'",String.class)).isEqualTo(before.get("full_name"));
        } finally { jdbc.update("update users set active=?,auth_version=? where username='test_staff'",before.get("active"),before.get("auth_version")); }
    }

    @Test void revokedSessionCanObtainAnonymousCsrfAndLoginAgain() throws Exception {
        var initial=token(null);login(initial,"test_admin","Admin-Test-Only-2026",200);
        long before=jdbc.queryForObject("select auth_version from users where username='test_admin'",Long.class);
        try {
            jdbc.update("update users set auth_version=auth_version+1 where username='test_admin'");
            var recovered=token(initial.session());
            assertThat(initial.session().isInvalid()).isTrue();
            assertThat(recovered.session()).isNotSameAs(initial.session());
            login(recovered,"test_admin","Admin-Test-Only-2026",200);
            mvc.perform(get("/api/auth/me").session(recovered.session())).andExpect(status().isOk());
        } finally { jdbc.update("update users set auth_version=? where username='test_admin'",before); }
    }
}
