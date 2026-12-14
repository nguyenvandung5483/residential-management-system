package com.bluemoon;

import com.bluemoon.config.DevDataInitializer;
import com.bluemoon.modules.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class PhaseOneIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired DevDataInitializer initializer;

    @Test
    void healthReadsRealMySql() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("MySQL"));
    }

    @Test
    void overviewReadsSeededAccountsWithoutExposingTheirDetails() throws Exception {
        String json = mvc.perform(get("/api/dev/overview")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value((int) users.count()))
                .andExpect(jsonPath("$.activeUsers").value((int) users.countByActiveTrue()))
                .andExpect(jsonPath("$.roles.length()").value(users.countByRole().size()))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain("password", "test_admin", "test_staff", "$2a$");
    }

    @Test
    void seedHashesPasswordsAndIsIdempotent() {
        var admin = users.findByUsername("test_admin").orElseThrow();
        var staff = users.findByUsername("test_staff").orElseThrow();
        assertThat(encoder.matches("Admin-Test-Only-2026", admin.getPasswordHash())).isTrue();
        assertThat(encoder.matches("Staff-Test-Only-2026", staff.getPasswordHash())).isTrue();
        long before = users.count();
        String hashBefore = admin.getPasswordHash();
        initializer.run(new DefaultApplicationArguments());
        assertThat(users.count()).isEqualTo(before);
        assertThat(users.findByUsername("test_admin").orElseThrow().getPasswordHash()).isEqualTo(hashBefore);
    }

    @Test
    void protectedEndpointsReturnConsistentJson() throws Exception {
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.fieldErrors").isMap());
    }

    @Test
    void mutationsStillRequireCsrf() throws Exception {
        mvc.perform(post("/api/dev/overview")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    }
}
