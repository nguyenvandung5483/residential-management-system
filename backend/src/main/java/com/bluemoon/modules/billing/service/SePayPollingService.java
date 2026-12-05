package com.bluemoon.modules.billing.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SePayPollingService {
    private static final Logger log = LoggerFactory.getLogger(SePayPollingService.class);
    private static final Pattern DONATION_PATTERN = Pattern.compile("UNG\\s*HO\\s*(\\d+)", Pattern.CASE_INSENSITIVE);

    public record DonationTransactionDto(
            String id,
            String campaignId,
            BigDecimal amount,
            String content,
            String transactionDate,
            String bankBrandName
    ) {}

    private final BillingService billingService;
    private final EmailNotificationService emailNotificationService;
    private final ObjectMapper objectMapper;
    private final java.util.Set<String> processedDonations = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Value("${bluemoon.payment.sepay-api-token:}")
    private String sepayApiToken;
    @org.springframework.beans.factory.annotation.Autowired
    private com.bluemoon.config.IntegrationSettings settings;

    public SePayPollingService(BillingService billingService,
                               EmailNotificationService emailNotificationService,
                               ObjectMapper objectMapper) {
        this.billingService = billingService;
        this.emailNotificationService = emailNotificationService;
        this.objectMapper = objectMapper;
    }

    @Scheduled(fixedDelay = 10000)
    public void pollRecentTransactions() {
        String sepayApiToken = settings == null ? this.sepayApiToken : settings.value("sepayApiToken");
        if (sepayApiToken == null || sepayApiToken.isBlank()) {
            return;
        }
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://my.sepay.vn/userapi/transactions/list?limit=20"))
                    .header("Authorization", "Bearer " + sepayApiToken.trim())
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return;
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode transactions = root.path("transactions");
            if (!transactions.isArray()) {
                return;
            }

            for (JsonNode tx : transactions) {
                BigDecimal amountIn = new BigDecimal(tx.path("amount_in").asText("0"));
                if (amountIn.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                String txId = "SEPAY-" + tx.path("id").asText();
                String content = tx.path("transaction_content").asText("");
                if (content.toUpperCase().contains("UNG HO") && processedDonations.add(txId)) {
                    emailNotificationService.sendDonationReceivedEmail(txId, content, amountIn);
                    continue;
                }
                try {
                    billingService.processIncomingTransfer(txId, content, amountIn);
                } catch (Exception ignored) {
                    // Ignore non-matching transfers or already-paid invoices
                }
            }
        } catch (Exception ex) {
            log.debug("SePay polling error: {}", ex.getMessage());
        }
    }

    public List<DonationTransactionDto> fetchDonationTransactions() {
        String sepayApiToken = settings == null ? this.sepayApiToken : settings.value("sepayApiToken");
        List<DonationTransactionDto> result = new ArrayList<>();
        if (sepayApiToken == null || sepayApiToken.isBlank()) {
            return result;
        }
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://my.sepay.vn/userapi/transactions/list?limit=50"))
                    .header("Authorization", "Bearer " + sepayApiToken.trim())
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return result;
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode transactions = root.path("transactions");
            if (!transactions.isArray()) {
                return result;
            }
            for (JsonNode tx : transactions) {
                BigDecimal amountIn = new BigDecimal(tx.path("amount_in").asText("0"));
                if (amountIn.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                String content = tx.path("transaction_content").asText("");
                Matcher matcher = DONATION_PATTERN.matcher(content);
                if (matcher.find()) {
                    result.add(new DonationTransactionDto(
                            "SEPAY-" + tx.path("id").asText(),
                            matcher.group(1),
                            amountIn,
                            content,
                            tx.path("transaction_date").asText(""),
                            tx.path("bank_brand_name").asText("MB")
                    ));
                }
            }
        } catch (Exception ex) {
            log.debug("SePay fetch donations error: {}", ex.getMessage());
        }
        return result;
    }
}
