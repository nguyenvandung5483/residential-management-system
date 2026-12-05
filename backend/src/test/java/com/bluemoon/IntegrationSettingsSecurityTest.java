package com.bluemoon;

import com.bluemoon.config.IntegrationSettings;
import com.bluemoon.config.IntegrationSettingsController;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SecurityConfig;
import com.bluemoon.security.SessionTerminator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(IntegrationSettingsController.class)
@Import(SecurityConfig.class)
class IntegrationSettingsSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean IntegrationSettings settings;
    @MockitoBean UserRepository users;
    @MockitoBean SessionTerminator sessions;

    @Test void onlyAdminCanReadAndUpdateAndWritesRequireCsrf() throws Exception {
        String endpoint = "/api/admin/integration-settings";
        mvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
        for (String role : new String[]{"STAFF", "RESIDENT"}) {
            mvc.perform(get(endpoint).with(user("other").roles(role))).andExpect(status().isForbidden());
            mvc.perform(put(endpoint).with(user("other").roles(role)).with(csrf())
                    .contentType("application/json").content("{}")).andExpect(status().isForbidden());
        }
        mvc.perform(get(endpoint).with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(put(endpoint).with(user("admin").roles("ADMIN"))
                .contentType("application/json").content("{}")).andExpect(status().isForbidden());
        mvc.perform(put(endpoint).with(user("admin").roles("ADMIN")).with(csrf())
                .contentType("application/json").content("{}")).andExpect(status().isOk());
    }
}
