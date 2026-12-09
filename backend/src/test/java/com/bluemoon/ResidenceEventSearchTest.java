package com.bluemoon;

import com.bluemoon.modules.household.service.ResidenceEventService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ResidenceEventSearchTest {
    @Test void keywordSearchSeparatesWhereClauseAndBindsAllSearchFields() {
        var jdbc = mock(JdbcTemplate.class);
        var service = new ResidenceEventService(jdbc, new ObjectMapper());
        var from = LocalDate.of(2026, 12, 1);
        var to = LocalDate.of(2026, 12, 9);

        service.search("103", "MOVE_IN", null, null, null, from, to, 0, 5, "effectiveDate,desc");

        var sql = ArgumentCaptor.forClass(String.class);
        var params = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).queryForObject(sql.capture(), eq(Long.class), params.capture());
        assertThat(sql.getValue()).contains("WHERE 1=1 AND (").doesNotContain("1=1AND");
        assertThat(params.getValue()).containsExactly("%103%", "%103%", "%103%", "%103%", "%103%", "MOVE_IN", from, to);
    }

    @Test void wildcardCharactersAreSearchedLiterally() {
        var jdbc = mock(JdbcTemplate.class);
        var service = new ResidenceEventService(jdbc, new ObjectMapper());
        service.search("A_10%", "", null, null, null, null, null, 0, 5, "effectiveDate,desc");
        var params = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).queryForObject(anyString(), eq(Long.class), params.capture());
        assertThat(params.getValue()).containsOnly("%a!_10!%%").hasSize(5);
    }
}
