package com.bluemoon;

import com.bluemoon.modules.billing.service.ArticleDonationService;
import com.bluemoon.modules.billing.service.SePayPollingService;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ArticleDonationServiceTest {
    @Test
    void mapsRecordedContributionsAndDoesNotCountBankTransferTwice() throws Exception {
        var jdbc = mock(JdbcTemplate.class);
        var sepay = mock(SePayPollingService.class);
        var rs = mock(ResultSet.class);
        when(rs.getString("source_transaction_id")).thenReturn("SEPAY-123");
        when(rs.getString("article_id")).thenReturn("article-1");
        when(rs.getString("apartment_code_snapshot")).thenReturn("104");
        when(rs.getString("note")).thenReturn("Ủng hộ quỹ khuyến học");
        when(rs.getString("payment_method")).thenReturn("QR");
        when(rs.getBigDecimal("amount")).thenReturn(new BigDecimal("500000"));
        when(rs.getObject("paid_at", LocalDateTime.class)).thenReturn(LocalDateTime.parse("2026-12-12T03:00:00"));
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<SePayPollingService.DonationTransactionDto>>any()))
                .thenAnswer(invocation -> List.of(invocation.<RowMapper<SePayPollingService.DonationTransactionDto>>getArgument(1).mapRow(rs, 0)));
        when(sepay.fetchDonationTransactions()).thenReturn(List.of(
                new SePayPollingService.DonationTransactionDto("SEPAY-123", "article-1", new BigDecimal("500000"), "UNG HO", "", "MB"),
                new SePayPollingService.DonationTransactionDto("SEPAY-456", "article-2", new BigDecimal("200000"), "UNG HO", "", "MB")));
        var result = new ArticleDonationService(jdbc, sepay).list();
        assertThat(result).hasSize(2);
        assertThat(result.get(0).campaignId()).isEqualTo("article-1");
        assertThat(result.get(0).content()).isEqualTo("Căn hộ 104 · Ủng hộ quỹ khuyến học");
        assertThat(result.get(0).transactionDate()).isEqualTo("12/12/2026 10:00");
        assertThat(result.stream().map(SePayPollingService.DonationTransactionDto::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo("700000");
    }
}
