package com.bluemoon;

import com.bluemoon.config.DevDataInitializer;
import com.bluemoon.config.DevOverviewController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
@ActiveProfiles("test")
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class NonDevIsolationTest {
    @Autowired ApplicationContext context;
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;

    @Test
    void devSeedAndSampleEndpointDoNotExistOutsideDevProfile() throws Exception {
        assertThat(context.getBeansOfType(DevDataInitializer.class)).isEmpty();
        assertThat(context.getBeansOfType(DevOverviewController.class)).isEmpty();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/health"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.status").value("UP"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.database").value("MySQL"));
    }
}
