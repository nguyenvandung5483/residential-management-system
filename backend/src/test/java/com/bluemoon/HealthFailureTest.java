package com.bluemoon;

import com.bluemoon.common.HealthController;
import com.bluemoon.common.exception.ApiExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class HealthFailureTest {
    @Test void databaseFailureReturnsUnavailableWithoutExposingConnectionDetails() throws Exception {
        var jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("SELECT 1", Integer.class)).thenThrow(
                new DataAccessResourceFailureException("jdbc:mysql://private-host/private_database password=private-password"));
        var mvc = MockMvcBuilders.standaloneSetup(new HealthController(jdbc))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        var response = mvc.perform(get("/api/health")).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("DATABASE_UNAVAILABLE"))
                .andReturn().getResponse().getContentAsString();
        assertThat(response).doesNotContain("private-host", "private_database", "private-password", "jdbc:mysql");
    }
}
