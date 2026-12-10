package com.bluemoon;

import com.bluemoon.modules.household.controller.ResidenceRequestController;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ResidenceRequestExportSearchTest {
    @Test void filteredRequestPagesKeepValidSqlAndManagementAuthorization() {
        var jdbc = mock(JdbcTemplate.class);
        var guard = mock(AdminWriteGuard.class);
        var controller = new ResidenceRequestController(jdbc, null, null, null, null, null,
                null, null, null, null, guard, new ObjectMapper(), null);
        var actor = new SessionUser(5L, "staff", "Staff", Role.STAFF, 0);
        controller.list(actor, "", "", "102", "", 2);
        var sql = ArgumentCaptor.forClass(String.class);
        var values = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).queryForList(sql.capture(), values.capture());
        assertThat(sql.getValue()).contains("where 1=1 and (").doesNotContain("1=1and");
        assertThat(values.getValue()).containsExactly("%102%", "%102%", "%102%", "%102%", "%102%", 40);
        verify(guard).authorizeManagementRead(eq(actor), anyString());
    }
}
