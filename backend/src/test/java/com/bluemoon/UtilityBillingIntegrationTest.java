package com.bluemoon;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.billing.service.BillingService;
import com.bluemoon.modules.fee.dto.AddPeriodFeeItemRequest;
import com.bluemoon.modules.fee.dto.CreateFeePeriodRequest;
import com.bluemoon.modules.fee.service.FeePeriodCollectionService;
import com.bluemoon.modules.fee.service.FeePeriodService;
import com.bluemoon.modules.fee.service.FeeTypeService;
import com.bluemoon.modules.fee.dto.CreateFeeTypeRequest;
import com.bluemoon.modules.household.dto.CreateHouseholdRequest;
import com.bluemoon.modules.household.service.HouseholdService;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.modules.utility.entity.UtilityType;
import com.bluemoon.modules.utility.service.UtilityCalculationService;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
@Transactional
class UtilityBillingIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired UserRepository users;
    @Autowired ApartmentRepository apartments;
    @Autowired HouseholdService households;
    @Autowired FeeTypeService feeTypes;
    @Autowired FeePeriodService periods;
    @Autowired FeePeriodCollectionService collection;
    @Autowired UtilityCalculationService calculator;
    @Autowired BillingService billing;

    SessionUser adminActor;
    MockHttpSession adminSession;
    MockHttpSession staffSession;
    MockHttpSession residentSession;

    String aptOccupiedCode;
    String aptVacantCode;
    String residentUsername;
    Long householdId;
    Long serviceFeeId;
    Long managementFeeId;
    boolean createdServiceFee;
    boolean createdManagementFee;

    @BeforeEach
    void setup() throws Exception {
        adminActor = SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        adminSession = login("test_admin", "Admin-Test-Only-2026");
        staffSession = login("test_staff", "Staff-Test-Only-2026");

        String tag = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        aptOccupiedCode = "U1-" + tag;
        aptVacantCode = "U2-" + tag;

        Apartment occupied = new Apartment();
        occupied.update(aptOccupiedCode, 1, new BigDecimal("80.00"));
        occupied = apartments.saveAndFlush(occupied);
        Apartment vacant = new Apartment();
        vacant.update(aptVacantCode, 1, new BigDecimal("70.00"));
        apartments.saveAndFlush(vacant);

        residentUsername = "util_res_" + tag.toLowerCase();
        String cccd = String.valueOf(100000000000L + (Math.abs(tag.hashCode()) % 899999999999L)).substring(0, 12);
        var hh = households.create(adminActor, new CreateHouseholdRequest(
                occupied.getId(),
                LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).minusMonths(4),
                null,
                new CreateHouseholdRequest.RepresentativeInput("Nguyen Van Dien", LocalDate.of(1990, 5, 10), Gender.MALE, "0901234567", cccd, null),
                new CreateHouseholdRequest.AccountInput(residentUsername, "Resident-Test-Only-2026", residentUsername + "@example.test")));
        householdId = Long.parseLong(hh.id());
        residentSession = login(residentUsername, "Resident-Test-Only-2026");

        var existingService = jdbc.queryForList("SELECT id FROM fee_types WHERE code = 'SERVICE'", Long.class);
        createdServiceFee = existingService.isEmpty();
        serviceFeeId = createdServiceFee ? ensureAreaFee("SERVICE", "Phí dịch vụ " + tag) : existingService.get(0);

        var existingMgmt = jdbc.queryForList("SELECT id FROM fee_types WHERE code = 'MANAGEMENT'", Long.class);
        createdManagementFee = existingMgmt.isEmpty();
        managementFeeId = createdManagementFee ? ensureAreaFee("MANAGEMENT", "Phí quản lý " + tag) : existingMgmt.get(0);
    }

    @AfterEach
    void cleanup() {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()) {
            return;
        }
        if (aptOccupiedCode != null && aptVacantCode != null) {
            jdbc.update("DELETE umr FROM utility_meter_readings umr JOIN apartments a ON a.id = umr.apartment_id WHERE a.code IN (?, ?)", aptOccupiedCode, aptVacantCode);
            jdbc.update("DELETE ii FROM invoice_items ii JOIN invoices i ON i.id = ii.invoice_id JOIN apartments a ON a.id = i.apartment_id WHERE a.code IN (?, ?)", aptOccupiedCode, aptVacantCode);
            jdbc.update("DELETE i FROM invoices i JOIN apartments a ON a.id = i.apartment_id WHERE a.code IN (?, ?)", aptOccupiedCode, aptVacantCode);
            jdbc.update("DELETE rr FROM residence_registrations rr JOIN households h ON rr.household_id = h.id JOIN apartments a ON a.id = h.apartment_id WHERE a.code IN (?, ?)", aptOccupiedCode, aptVacantCode);
            jdbc.update("DELETE e FROM residence_events e JOIN households h ON e.household_id = h.id JOIN apartments a ON a.id = h.apartment_id WHERE a.code IN (?, ?)", aptOccupiedCode, aptVacantCode);
            jdbc.update("DELETE e FROM residence_events e JOIN apartments a ON a.id = e.apartment_id WHERE a.code IN (?, ?)", aptOccupiedCode, aptVacantCode);
            jdbc.update("DELETE r FROM residents r JOIN households h ON r.household_id = h.id JOIN apartments a ON a.id = h.apartment_id WHERE a.code IN (?, ?)", aptOccupiedCode, aptVacantCode);
            jdbc.update("DELETE h FROM households h JOIN apartments a ON a.id = h.apartment_id WHERE a.code IN (?, ?)", aptOccupiedCode, aptVacantCode);
            jdbc.update("DELETE FROM apartments WHERE code IN (?, ?)", aptOccupiedCode, aptVacantCode);
        }
        if (residentUsername != null) {
            jdbc.update("DELETE FROM users WHERE username = ?", residentUsername);
        }
        if (createdServiceFee && serviceFeeId != null) {
            jdbc.update("DELETE FROM fee_types WHERE id = ?", serviceFeeId);
        }
        if (createdManagementFee && managementFeeId != null) {
            jdbc.update("DELETE FROM fee_types WHERE id = ?", managementFeeId);
        }
    }

    private Long ensureAreaFee(String code, String name) {
        var existing = jdbc.queryForList("SELECT id FROM fee_types WHERE code = ?", Long.class, code);
        if (!existing.isEmpty()) return existing.get(0);
        return Long.parseLong(feeTypes.create(adminActor, new CreateFeeTypeRequest(code, name, null)).id());
    }

    private MockHttpSession login(String username, String password) throws Exception {
        var csrfRes = mvc.perform(get("/api/auth/csrf")).andReturn();
        MockHttpSession session = (MockHttpSession) csrfRes.getRequest().getSession();
        JsonNode csrf = mapper.readTree(csrfRes.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login")
                        .session(session)
                        .header(csrf.get("headerName").asText(), csrf.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk());
        return session;
    }

    private JsonNode csrf(MockHttpSession session) throws Exception {
        var res = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        return mapper.readTree(res.getResponse().getContentAsString());
    }

    private YearMonth findAvailablePastMonth(int offsetMonths) {
        YearMonth ym = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")).minusMonths(offsetMonths);
        while (jdbc.queryForObject(
                "SELECT COUNT(*) FROM fee_periods WHERE year = ? AND month = ?",
                Integer.class, ym.getYear(), ym.getMonthValue()) > 0) {
            ym = ym.minusMonths(1);
        }
        return ym;
    }

    private Long createAndStartPastPeriod(int offsetMonths) {
        YearMonth ym = findAvailablePastMonth(offsetMonths);
        LocalDate endOfServiceMonth = ym.atEndOfMonth();
        var created = periods.create(adminActor, new CreateFeePeriodRequest(
                ym.getYear(),
                ym.getMonthValue(),
                "Kỳ test " + ym,
                null,
                endOfServiceMonth.plusDays(15),
                endOfServiceMonth.plusDays(25), com.bluemoon.modules.fee.entity.FeePeriodType.MONTHLY_GENERAL, null, List.of()));
        Long pid = Long.parseLong(created.id());
        periods.addItem(adminActor, pid, new AddPeriodFeeItemRequest(serviceFeeId, new BigDecimal("5000.00")));
        periods.addItem(adminActor, pid, new AddPeriodFeeItemRequest(managementFeeId, new BigDecimal("7000.00")));
        return pid;
    }

    @Test
    void tierCalculationIsExactWithVatAndEnvFee() {
        var elecTiers = calculator.activeTiers(UtilityType.ELECTRICITY, LocalDate.now());
        var elec = calculator.calculate(UtilityType.ELECTRICITY, new BigDecimal("100"), new BigDecimal("255"), false, elecTiers);
        assertThat(elec.consumption()).isEqualByComparingTo("155.00");
        assertThat(elec.tiers()).hasSize(3);
        assertThat(elec.subtotal()).isEqualByComparingTo("317355");
        assertThat(elec.vatAmount()).isEqualByComparingTo("25388");
        assertThat(elec.envFeeAmount()).isEqualByComparingTo("0");
        assertThat(elec.totalAmount()).isEqualByComparingTo("342743");

        var waterTiers = calculator.activeTiers(UtilityType.WATER, LocalDate.now());
        var water = calculator.calculate(UtilityType.WATER, new BigDecimal("10"), new BigDecimal("35"), false, waterTiers);
        assertThat(water.consumption()).isEqualByComparingTo("25.00");
        assertThat(water.tiers()).hasSize(3);
        assertThat(water.subtotal()).isEqualByComparingTo("264000");
        assertThat(water.envFeeAmount()).isEqualByComparingTo("26400");
        assertThat(water.vatAmount()).isEqualByComparingTo("13200");
        assertThat(water.totalAmount()).isEqualByComparingTo("303600");

        var zero = calculator.calculate(UtilityType.ELECTRICITY, new BigDecimal("50"), new BigDecimal("50"), false, elecTiers);
        assertThat(zero.consumption()).isEqualByComparingTo("0.00");
        assertThat(zero.totalAmount()).isEqualByComparingTo("0");
        assertThat(zero.tiers()).isEmpty();
    }

    @Test
    void tariffEndpointsEnforceRoleAuthorizationAndContinuousRanges() throws Exception {
        mvc.perform(get("/api/utility-tariffs")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/utility-tariffs").session(residentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].utilityType").value("ELECTRICITY"))
                .andExpect(jsonPath("$[1].utilityType").value("WATER"));

        var validPayload = Map.of(
                "vatRate", 8,
                "envFeeRate", 0,
                "tiers", List.of(
                        Map.of("fromValue", 0, "toValue", 100, "unitPrice", 2000),
                        Map.of("fromValue", 100, "unitPrice", 3000)));
        var staffCsrf = csrf(staffSession);
        mvc.perform(put("/api/utility-tariffs/ELECTRICITY")
                        .session(staffSession)
                        .header(staffCsrf.get("headerName").asText(), staffCsrf.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(validPayload)))
                .andExpect(status().isForbidden());

        var gappedPayload = Map.of(
                "vatRate", 8,
                "envFeeRate", 0,
                "tiers", List.of(
                        Map.of("fromValue", 0, "toValue", 50, "unitPrice", 2000),
                        Map.of("fromValue", 60, "unitPrice", 3000)));
        var adminCsrf = csrf(adminSession);
        mvc.perform(put("/api/utility-tariffs/ELECTRICITY")
                        .session(adminSession)
                        .header(adminCsrf.get("headerName").asText(), adminCsrf.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(gappedPayload)))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/utility-tariffs/ELECTRICITY")
                        .session(adminSession)
                        .header(adminCsrf.get("headerName").asText(), adminCsrf.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(validPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tiers.length()").value(2));
    }

    @Test
    void excelTemplatePreviewConfirmIntegratesWithInvoiceQrReceiptAndPaidLock() throws Exception {
        Long prevPid = createAndStartPastPeriod(3);
        // Seed previous period reading for occupied apt (10 -> 110 kWh, 5 -> 15 m3)
        var c1 = csrf(adminSession);
        mvc.perform(post("/api/fee-periods/" + prevPid + "/utility-readings/confirm")
                        .session(adminSession)
                        .header(c1.get("headerName").asText(), c1.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("rows", List.of(Map.of(
                                "apartmentCode", aptOccupiedCode,
                                "electricityPrevious", 10,
                                "electricityCurrent", 110,
                                "electricityMeterReset", false,
                                "waterPrevious", 5,
                                "waterCurrent", 15,
                                "waterMeterReset", false))))))
                .andExpect(status().isOk());

        Long currentPid = createAndStartPastPeriod(1);
        collection.start(adminActor, currentPid);

        // 1. Download template for current period -> old readings must match 110 & 15
        byte[] tplBytes = mvc.perform(get("/api/fee-periods/" + currentPid + "/utility-readings/template")
                        .session(staffSession))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        try (XSSFWorkbook tpl = new XSSFWorkbook(new ByteArrayInputStream(tplBytes))) {
            Sheet sheet = tpl.getSheetAt(0);
            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Mã căn");
            Row found = null;
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                if (aptOccupiedCode.equals(sheet.getRow(r).getCell(0).getStringCellValue())) {
                    found = sheet.getRow(r);
                    break;
                }
            }
            assertThat(found).isNotNull();
            assertThat(found.getCell(2).getNumericCellValue()).isEqualTo(110.0);
            assertThat(found.getCell(5).getNumericCellValue()).isEqualTo(15.0);
        }

        // 2. Preview invalid workbook -> returns errors list without DB mutation
        byte[] invalidXlsx = buildWorkbook(List.of(
                List.of(aptOccupiedCode, "Head", 110, 90, 0, 15, 25, 0, ""),
                List.of(aptVacantCode, "Vacant", 0, 10, 0, 0, 5, 0, ""),
                List.of("MISSING-999", "Unknown", 0, 10, 0, 0, 5, 0, "")));
        var c2 = csrf(staffSession);
        String invalidJson = mvc.perform(multipart("/api/fee-periods/" + currentPid + "/utility-readings/preview")
                        .file(new MockMultipartFile("file", "bad.xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", invalidXlsx))
                        .session(staffSession)
                        .header(c2.get("headerName").asText(), c2.get("token").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andReturn().getResponse().getContentAsString();
        JsonNode invalidNode = mapper.readTree(invalidJson);
        assertThat(invalidNode.get("errors").size()).isGreaterThanOrEqualTo(3);

        // 3. Preview valid workbook with spike warning (110 -> 610 = 500 kWh > 3*100)
        byte[] validXlsx = buildWorkbook(List.of(
                List.of(aptOccupiedCode, "Nguyen Van Dien", 110, 610, 0, 15, 40, 0, "Tháng cao điểm")));
        var c3 = csrf(staffSession);
        String validPreview = mvc.perform(multipart("/api/fee-periods/" + currentPid + "/utility-readings/preview")
                        .file(new MockMultipartFile("file", "good.xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", validXlsx))
                        .session(staffSession)
                        .header(c3.get("headerName").asText(), c3.get("token").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.warnings.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        JsonNode previewNode = mapper.readTree(validPreview);
        assertThat(previewNode.get("previewRows").get(0).get("waterAmount").decimalValue()).isEqualByComparingTo("303600");

        // 4. Confirm readings -> merges into existing UNPAID invoice (80 * (5000+7000) = 960,000 + elec + water)
        var c4 = csrf(adminSession);
        mvc.perform(post("/api/fee-periods/" + currentPid + "/utility-readings/confirm")
                        .session(adminSession)
                        .header(c4.get("headerName").asText(), c4.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("rows", List.of(Map.of(
                                "apartmentCode", aptOccupiedCode,
                                "electricityPrevious", 110,
                                "electricityCurrent", 265,
                                "electricityMeterReset", false,
                                "waterPrevious", 15,
                                "waterCurrent", 40,
                                "waterMeterReset", false,
                                "note", "Xác nhận tháng test"))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedInvoices").value(1));

        // Expected total = 960000 + 342743 + 303600 = 1606343
        BigDecimal expectedTotal = new BigDecimal("1606343");
        String myInvoicesJson = mvc.perform(get("/api/billing/invoices/my").session(residentSession))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode targetInv = null;
        for (JsonNode inv : mapper.readTree(myInvoicesJson)) {
            if (inv.get("feePeriodId").asLong() == currentPid) targetInv = inv;
        }
        assertThat(targetInv).isNotNull();
        assertThat(targetInv.get("totalAmount").decimalValue()).isEqualByComparingTo(expectedTotal);

        // Resident detail & QR use updated totalAmount and expose tierBreakdown
        long invoiceId = targetInv.get("id").asLong();
        mvc.perform(get("/api/billing/invoices/" + invoiceId + "/qr").session(residentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(1606343));
        mvc.perform(get("/api/invoices/" + invoiceId).session(residentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.unitSnapshot=='VND/kWh')].tierBreakdown.totalAmount").value(342743))
                .andExpect(jsonPath("$.items[?(@.unitSnapshot=='VND/m3')].tierBreakdown.envFeeAmount").value(26400));

        // 5. Pay via incoming SePay transfer -> receipt issued & further meter overwrite blocked (409)
        billing.processIncomingTransfer("TX-UTIL-" + UUID.randomUUID(), "BM" + currentPid + "H" + householdId, expectedTotal);
        var c5 = csrf(adminSession);
        mvc.perform(post("/api/fee-periods/" + currentPid + "/utility-readings/confirm")
                        .session(adminSession)
                        .header(c5.get("headerName").asText(), c5.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("rows", List.of(Map.of(
                                "apartmentCode", aptOccupiedCode,
                                "electricityPrevious", 110,
                                "electricityCurrent", 270,
                                "electricityMeterReset", false,
                                "waterPrevious", 15,
                                "waterCurrent", 40,
                                "waterMeterReset", false))))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVOICE_ALREADY_PAID"));
    }

    @Test
    void meterResetAndEarlyImportBeforeStartMergeCleanly() throws Exception {
        Long earlyPid = createAndStartPastPeriod(2);
        var c1 = csrf(adminSession);
        mvc.perform(post("/api/fee-periods/" + earlyPid + "/utility-readings/confirm")
                        .session(adminSession)
                        .header(c1.get("headerName").asText(), c1.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("rows", List.of(Map.of(
                                "apartmentCode", aptOccupiedCode,
                                "electricityPrevious", 9980,
                                "electricityCurrent", 25,
                                "electricityMeterReset", true,
                                "waterPrevious", 100,
                                "waterCurrent", 110,
                                "waterMeterReset", false))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdInvoices").value(1));

        // Now start period -> should append SERVICE & MANAGEMENT to existing invoice without dropping ELECTRICITY & WATER
        collection.start(adminActor, earlyPid);
        Integer itemCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM invoice_items x JOIN invoices i ON i.id = x.invoice_id WHERE i.fee_period_id = ? AND i.household_id = ?",
                Integer.class, earlyPid, householdId);
        assertThat(itemCount).isEqualTo(4);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void previewRunsCleanlyInRealReadOnlyTransaction() throws Exception {
        MockHttpSession realAdmin = login("test_admin", "Admin-Test-Only-2026");
        var csrfToken = csrf(realAdmin);
        byte[] validXlsx = buildWorkbook(List.of(
                List.of("A101", "Test", 0, 10, 0, 0, 5, 0, "")));
        mvc.perform(multipart("/api/fee-periods/999999999/utility-readings/preview")
                        .file(new MockMultipartFile("file", "sample.xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", validXlsx))
                        .session(realAdmin)
                        .header(csrfToken.get("headerName").asText(), csrfToken.get("token").asText()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("FEE_PERIOD_NOT_FOUND"));
    }

    @Test
    void separateUtilityAndSpecialPeriodsCoexistWithMonthlyPeriodAndSupportFixedHouseholdFees() throws Exception {
        // 1. Create standard MONTHLY_GENERAL period in current unfinished month, mark invoice PAID
        YearMonth ym = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        if (jdbc.queryForObject(
                "SELECT COUNT(*) FROM fee_periods WHERE year = ? AND month = ? AND period_type = 'MONTHLY_GENERAL'",
                Integer.class, ym.getYear(), ym.getMonthValue()) > 0) {
            ym = findAvailablePastMonth(4);
        }
        LocalDate endOfMonth = ym.atEndOfMonth();
        var monthly = periods.create(adminActor, new CreateFeePeriodRequest(
                ym.getYear(), ym.getMonthValue(), "Thu phí chung cư " + ym, null,
                endOfMonth.plusDays(15), endOfMonth.plusDays(25), com.bluemoon.modules.fee.entity.FeePeriodType.MONTHLY_GENERAL, null, List.of()));
        Long monthlyPid = Long.parseLong(monthly.id());
        periods.addItem(adminActor, monthlyPid, new AddPeriodFeeItemRequest(serviceFeeId, new BigDecimal("5000.00")));
        periods.addItem(adminActor, monthlyPid, new AddPeriodFeeItemRequest(managementFeeId, new BigDecimal("7000.00")));

        // Duplicate MONTHLY_GENERAL in same month must still fail with FEE_PERIOD_EXISTS
        var cDup = csrf(adminSession);
        mvc.perform(post("/api/fee-periods")
                        .session(adminSession)
                        .header(cDup.get("headerName").asText(), cDup.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "year", ym.getYear(),
                                "month", ym.getMonthValue(),
                                "name", "Trùng tổng hợp " + ym,
                                "dueDate", endOfMonth.plusDays(15).toString(),
                                "expectedEndDate", endOfMonth.plusDays(25).toString(),
                                "periodType", "MONTHLY_GENERAL"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FEE_PERIOD_EXISTS"));

        // 2. Create separate UTILITY period in the exact same (year, month) with dueDate inside same month
        LocalDate dueSameMonth = ym.atDay(20);
        var cUtil = csrf(adminSession);
        String utilJson = mvc.perform(post("/api/fee-periods")
                        .session(adminSession)
                        .header(cUtil.get("headerName").asText(), cUtil.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "year", ym.getYear(),
                                "month", ym.getMonthValue(),
                                "name", "Thu tiền Điện – Nước " + ym,
                                "dueDate", dueSameMonth.toString(),
                                "expectedEndDate", endOfMonth.toString(),
                                "periodType", "UTILITY"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.periodType").value("UTILITY"))
                .andReturn().getResponse().getContentAsString();
        Long utilityPid = mapper.readTree(utilJson).get("id").asLong();

        // Confirm utility Excel readings & start UTILITY period immediately without SERVICE/MANAGEMENT
        var cConfirm = csrf(adminSession);
        mvc.perform(post("/api/fee-periods/" + utilityPid + "/utility-readings/confirm")
                        .session(adminSession)
                        .header(cConfirm.get("headerName").asText(), cConfirm.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("rows", List.of(Map.of(
                                "apartmentCode", aptOccupiedCode,
                                "electricityPrevious", 10,
                                "electricityCurrent", 60,
                                "electricityMeterReset", false,
                                "waterPrevious", 5,
                                "waterCurrent", 15,
                                "waterMeterReset", false))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdInvoices").value(1));

        var startUtil = collection.start(adminActor, utilityPid);
        assertThat(startUtil.invoiceCount()).isEqualTo(1);

        // 3. Create a separate SPECIAL period in the same month for a household fee.
        Long extraFeeId = jdbc.queryForObject("SELECT id FROM fee_types WHERE code = 'EXTRA_FEE'", Long.class);
        var cSpec = csrf(adminSession);
        String specJson = mvc.perform(post("/api/fee-periods")
                        .session(adminSession)
                        .header(cSpec.get("headerName").asText(), cSpec.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "year", ym.getYear(),
                                "month", ym.getMonthValue(),
                                "name", "Khoản thu riêng " + ym,
                                "dueDate", dueSameMonth.toString(),
                                "expectedEndDate", endOfMonth.toString(),
                                "periodType", "SPECIAL"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.periodType").value("SPECIAL"))
                .andReturn().getResponse().getContentAsString();
        Long specialPid = mapper.readTree(specJson).get("id").asLong();

        periods.addItem(adminActor, specialPid, new AddPeriodFeeItemRequest(extraFeeId, new BigDecimal("200000.00")));
        var startSpec = collection.start(adminActor, specialPid);
        assertThat(startSpec.invoiceCount()).isGreaterThanOrEqualTo(1);
        BigDecimal wifiInvoiceAmount = jdbc.queryForObject(
                "SELECT total_amount FROM invoices WHERE fee_period_id = ? AND household_id = ?",
                BigDecimal.class, specialPid, householdId);
        assertThat(wifiInvoiceAmount).isEqualByComparingTo("200000");

        // 4. Create adhoc SPECIAL period with adhocAmount directly -> auto-attaches EXTRA_FEE with period name snapshot
        var cAdhoc = csrf(adminSession);
        String adhocName = "Thu quỹ sửa thang máy tòa A";
        String adhocJson = mvc.perform(post("/api/fee-periods")
                        .session(adminSession)
                        .header(cAdhoc.get("headerName").asText(), cAdhoc.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "year", ym.getYear(),
                                "month", ym.getMonthValue(),
                                "name", adhocName,
                                "dueDate", dueSameMonth.toString(),
                                "expectedEndDate", endOfMonth.toString(),
                                "periodType", "SPECIAL",
                                "adhocAmount", "350000"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.periodType").value("SPECIAL"))
                .andExpect(jsonPath("$.feeItemCount").value(1))
                .andReturn().getResponse().getContentAsString();
        Long adhocPid = mapper.readTree(adhocJson).get("id").asLong();

        collection.start(adminActor, adhocPid);
        String itemNameSnapshot = jdbc.queryForObject(
                "SELECT ii.fee_name_snapshot FROM invoice_items ii JOIN invoices i ON i.id = ii.invoice_id WHERE i.fee_period_id = ? AND i.household_id = ?",
                String.class, adhocPid, householdId);
        assertThat(itemNameSnapshot).isEqualTo(adhocName);
        BigDecimal adhocTotal = jdbc.queryForObject(
                "SELECT total_amount FROM invoices WHERE fee_period_id = ? AND household_id = ?",
                BigDecimal.class, adhocPid, householdId);
        assertThat(adhocTotal).isEqualByComparingTo("350000");
    }

    private static byte[] buildWorkbook(List<List<Object>> rows) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("ChiSo");
            List<String> headers = List.of(
                    "Mã căn", "Chủ hộ hiện tại",
                    "Chỉ số điện cũ", "Chỉ số điện mới", "Thay đồng hồ điện (0/1)",
                    "Chỉ số nước cũ", "Chỉ số nước mới", "Thay đồng hồ nước (0/1)", "Ghi chú");
            Row h = sheet.createRow(0);
            for (int i = 0; i < headers.size(); i++) h.createCell(i).setCellValue(headers.get(i));
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r + 1);
                List<Object> vals = rows.get(r);
                for (int c = 0; c < vals.size(); c++) {
                    Object v = vals.get(c);
                    if (v instanceof Number n) row.createCell(c).setCellValue(n.doubleValue());
                    else if (v != null) row.createCell(c).setCellValue(v.toString());
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }
}
