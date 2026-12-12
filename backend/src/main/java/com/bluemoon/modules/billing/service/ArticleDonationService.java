package com.bluemoon.modules.billing.service;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ArticleDonationService {
    private final JdbcTemplate jdbc;
    private final SePayPollingService sepay;

    public ArticleDonationService(JdbcTemplate jdbc, SePayPollingService sepay) {
        this.jdbc = jdbc;
        this.sepay = sepay;
    }

    @Transactional(readOnly = true)
    public List<SePayPollingService.DonationTransactionDto> list() {
        var result = new LinkedHashMap<String, SePayPollingService.DonationTransactionDto>();
        jdbc.query("""
                SELECT r.id, r.source_transaction_id, r.amount, r.paid_at,
                       r.apartment_code_snapshot, r.note, r.payment_method, a.article_id
                FROM receipts r
                JOIN donation_campaign_articles a ON a.donation_campaign_id = r.donation_campaign_id
                WHERE r.receipt_type = 'DONATION'
                ORDER BY r.paid_at DESC, r.id DESC
                """, (rs, row) -> {
            String source = rs.getString("source_transaction_id");
            String id = source == null ? "RECEIPT-" + rs.getLong("id") : source;
            String note = rs.getString("note");
            String content = "Căn hộ " + rs.getString("apartment_code_snapshot")
                    + (note == null || note.isBlank() ? " đóng góp tự nguyện" : " · " + note);
            String date = rs.getObject("paid_at", java.time.LocalDateTime.class)
                    .atZone(ZoneId.of("UTC")).withZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh"))
                    .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
            return new SePayPollingService.DonationTransactionDto(id, rs.getString("article_id"),
                    rs.getBigDecimal("amount"), content, date, rs.getString("payment_method"));
        }).forEach(tx -> result.put(tx.id() + ":" + tx.campaignId(), tx));
        for (var tx : sepay.fetchDonationTransactions()) {
            // One bank transaction may already have a receipt. Count it once.
            if (result.values().stream().noneMatch(saved -> saved.id().equals(tx.id()))) {
                result.put(tx.id() + ":" + tx.campaignId(), tx);
            }
        }
        return List.copyOf(result.values());
    }

    @Transactional(readOnly = true)
    public List<SePayPollingService.DonationTransactionDto> forArticle(String articleId) {
        return jdbc.query("""
                SELECT r.id, r.amount, r.paid_at, r.apartment_code_snapshot, r.note, r.payment_method
                FROM receipts r JOIN donation_campaign_articles a ON a.donation_campaign_id=r.donation_campaign_id
                WHERE a.article_id=? AND r.receipt_type='DONATION' ORDER BY r.paid_at DESC,r.id DESC
                """, (rs,row) -> new SePayPollingService.DonationTransactionDto(
                    "RECEIPT-"+rs.getLong("id"), articleId, rs.getBigDecimal("amount"),
                    "Căn hộ "+rs.getString("apartment_code_snapshot") + (rs.getString("note")==null ? " đóng góp tự nguyện" : " · "+rs.getString("note")),
                    rs.getObject("paid_at",java.time.LocalDateTime.class).atZone(ZoneId.of("UTC"))
                        .withZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh")).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")),
                    rs.getString("payment_method")), articleId);
    }
}
