package com.bluemoon;

import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.service.*;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
@Transactional
class FeePeriodIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired FeePeriodPricingService pricing;
    @Autowired FeePeriodService periods;
    @Autowired FeeTypeService fees;
    @Autowired UserRepository users;
    MockHttpSession admin, staff, resident;
    SessionUser adminActor, staffActor;
    Long serviceId, managementId;

    @BeforeEach void setup() throws Exception {
        assertThat(jdbc.queryForObject("select count(*) from fee_types where code in ('SERVICE','MANAGEMENT')", Integer.class)).as("Use isolated financial test data").isZero();
        admin = login("test_admin", "Admin-Test-Only-2026"); staff = login("test_staff", "Staff-Test-Only-2026");
        adminActor = SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        staffActor = SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        serviceId = Long.valueOf(fees.create(adminActor, new CreateFeeTypeRequest("SERVICE", "Phí dịch vụ", null)).id());
        managementId = Long.valueOf(fees.create(staffActor, new CreateFeeTypeRequest("MANAGEMENT", "Phí quản lý", null)).id());
        String username = "period_res_" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("insert into users(username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values(?,?,'Period Resident','RESIDENT',true,0,now(6),now(6))",
                username, encoder.encode("Resident-Test-Only-2026"));
        resident = login(username, "Resident-Test-Only-2026");
    }
    MockHttpSession login(String username, String password) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession(); var token = mapper.readTree(result.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session).header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk());
        return session;
    }
    ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        if (body.containsKey("year") && !body.containsKey("items")) { var explicit = new HashMap<String,Object>(body); explicit.put("items", List.of()); body = explicit; }
        if(body.containsKey("year") && body.containsKey("month") && !body.containsKey("name")) { var named=new HashMap<String,Object>(body);named.put("name","Test collection "+body.get("month")+"/"+body.get("year"));body=named; }
        if(body.containsKey("year") && body.containsKey("month") && !body.containsKey("dueDate")) { var dated=new HashMap<String,Object>(body);var dates=FeePeriodTestRequests.create(((Number)body.get("year")).intValue(),((Number)body.get("month")).intValue());dated.put("dueDate",dates.dueDate().toString());dated.put("expectedEndDate",dates.expectedEndDate().toString());body=dated; }
        var result = mvc.perform(get("/api/auth/csrf").session(session)).andReturn(); var token = mapper.readTree(result.getResponse().getContentAsString());
        return mvc.perform(request.session(session).header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)));
    }
    String create(MockHttpSession session, int year, int month) throws Exception {
        return mapper.readTree(write(session, post("/api/fee-periods"), Map.of("year", year, "month", month))
                .andExpect(status().isCreated()).andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("OPEN")).andExpect(jsonPath("$.pricingLockedAt").isEmpty())
                .andReturn().getResponse().getContentAsString()).get("id").asText();
    }
    ResultActions add(MockHttpSession session, String period, Long fee, String price) throws Exception {
        return write(session, post("/api/fee-periods/" + period + "/items"), Map.of("feeTypeId", fee, "unitPrice", price));
    }
    String itemUrl(String period, Long fee) { return "/api/fee-periods/" + period + "/items/" + fee; }

    @Test void automaticallySelectsFeesAndRequiresPricesBeforeIssuance() {
        var request = FeePeriodTestRequests.create(2038, 3);
        var result = periods.create(adminActor, new CreateFeePeriodRequest(request.year(), request.month(), request.name(), request.description(), request.dueDate(), request.expectedEndDate()));
        Long id = Long.valueOf(result.id());
        var detail = periods.detail(adminActor, id);
        assertThat(detail.items()).extracting(PeriodFeeItemResponse::feeTypeId)
                .contains(serviceId.toString(), managementId.toString());
        assertThat(detail.items().stream().filter(i -> i.feeTypeId().equals(serviceId.toString())).findFirst().orElseThrow().unitPrice()).isNull();
        assertThatThrownBy(() -> pricing.lockForIssuance(adminActor, id)).hasMessageContaining("Chưa nhập đơn giá");
    }

    @Test void defaultPriceChangesOnlyAffectNewPeriods() {
        fees.update(adminActor, serviceId, new UpdateFeeTypeRequest("Phí dịch vụ", null, new BigDecimal("5000.50")));
        var first = FeePeriodTestRequests.create(2038, 4);
        Long firstId = Long.valueOf(periods.create(adminActor, new CreateFeePeriodRequest(first.year(), first.month(), first.name(), null, first.dueDate(), first.expectedEndDate())).id());
        fees.update(adminActor, serviceId, new UpdateFeeTypeRequest("Phí dịch vụ", null, new BigDecimal("6000.25")));
        var second = FeePeriodTestRequests.create(2038, 5);
        Long secondId = Long.valueOf(periods.create(adminActor, new CreateFeePeriodRequest(second.year(), second.month(), second.name(), null, second.dueDate(), second.expectedEndDate())).id());
        assertThat(periods.item(adminActor, firstId, serviceId).unitPrice()).isEqualTo("5000.50");
        assertThat(periods.item(adminActor, secondId, serviceId).unitPrice()).isEqualTo("6000.25");
    }

    @Test void createsPeriodWithSelectedPricesAndAllowsEditingAndRemoval() throws Exception {
        var response = write(admin, post("/api/fee-periods"), Map.of("year", 2038, "month", 1,
                "items", List.of(Map.of("feeTypeId", serviceId, "unitPrice", "5000.50"),
                        Map.of("feeTypeId", managementId, "unitPrice", "7000.00"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.feeItemCount").value(2))
                .andReturn().getResponse();
        String id = mapper.readTree(response.getContentAsString()).get("id").asText();
        mvc.perform(get(itemUrl(id, serviceId)).session(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.unitPrice").value("5000.50"));
        write(admin, put(itemUrl(id, serviceId)), Map.of("unitPrice", "6000.25")).andExpect(status().isOk());
        write(admin, delete(itemUrl(id, managementId)), Map.of()).andExpect(status().isNoContent());
        mvc.perform(get("/api/fee-periods/" + id).session(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].unitPrice").value("6000.25"));
    }

    @Test void rejectsInvalidInitialPriceWithoutCreatingPeriod() throws Exception {
        write(admin, post("/api/fee-periods"), Map.of("year", 2038, "month", 2,
                "items", List.of(Map.of("feeTypeId", serviceId, "unitPrice", "0"))))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from fee_periods where year=2038 and month=2", Integer.class)).isZero();
    }

    @Test void createsUniqueCalendarPeriodAndPreservesCreatorAndImmutableFields() throws Exception {
        String id = create(staff, 2026, 12);
        mvc.perform(get("/api/fee-periods/" + id).session(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.period.displayName").value("12/2026"))
                .andExpect(jsonPath("$.period.createdBy").value(staffActor.id().toString()))
                .andExpect(jsonPath("$.items.length()").value(0));
        write(admin, post("/api/fee-periods"), Map.of("year", 2026, "month", 12)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FEE_PERIOD_EXISTS"));
        create(admin, 2027, 12); create(admin, 2026, 11);
        create(admin, 1, 1); create(admin, 9999, 11);
        write(admin, put("/api/fee-periods/" + id), Map.of("year", 2027, "month", 1)).andExpect(status().isBadRequest());
        write(admin, delete("/api/fee-periods/" + id), Map.of()).andExpect(status().isMethodNotAllowed());
    }

    @Test void configuresExactDecimalsAndOnlyEditsTheRequestedPeriodAndFee() throws Exception {
        String a = create(admin, 2026, 1), b = create(staff, 2026, 2);
        add(admin, a, serviceId, "9999999999999.99").andExpect(status().isCreated()).andExpect(jsonPath("$.unitPrice").value("9999999999999.99"))
                .andExpect(jsonPath("$.unit").value("VND/M2/MONTH"));
        add(staff, b, serviceId, "0.01").andExpect(status().isCreated());
        add(staff, a, managementId, "1e2").andExpect(status().isCreated()).andExpect(jsonPath("$.unitPrice").value("100.00"));
        write(staff, put(itemUrl(a, serviceId)), Map.of("unitPrice", "123.45"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.unitPrice").value("123.45"));
        mvc.perform(get(itemUrl(b, serviceId)).session(staff)).andExpect(status().isOk()).andExpect(jsonPath("$.unitPrice").value("0.01"));
        assertThat(jdbc.queryForObject("select unit_price from period_fee_items where fee_period_id=? and fee_type_id=?", BigDecimal.class, a, serviceId))
                .isEqualByComparingTo("123.45");
        add(admin, a, serviceId, "200.00").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PERIOD_FEE_ITEM_EXISTS"));
        write(admin, delete(itemUrl(a, serviceId)), Map.of()).andExpect(status().isNoContent());
    }

    @ParameterizedTest @ValueSource(strings = {"0", "-1", "0.001", "1.234", "10000000000000.00", "NaN"})
    void rejectsInvalidPricesWithoutRoundingOrCreatingRows(String value) throws Exception {
        String id = create(admin, 2026, 3);
        add(admin, id, serviceId, value).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from period_fee_items where fee_period_id=?", Integer.class, id)).isZero();
        add(admin, id, serviceId, "1.23").andExpect(status().isCreated());
        write(staff, put(itemUrl(id, serviceId)), Map.of("unitPrice", value)).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select unit_price from period_fee_items where fee_period_id=?", BigDecimal.class, id)).isEqualByComparingTo("1.23");
    }

    @Test void validatesCalendarRequiredFieldsUnknownFieldsAndReferences() throws Exception {
        for (var body : List.of(Map.of("year", 0, "month", 1), Map.of("year", 10000, "month", 1), Map.of("year", 2026, "month", 0),
                Map.of("year", 2026, "month", 13), Map.of("year", 2026), Map.of("month", 1), Map.of("year", 2026, "month", 1, "createdBy", 1),
                Map.of("year", 2026, "month", 1, "unexpected", "Unsupported"), Map.of("year", 2026, "month", 1, "status", "CLOSED")))
            write(admin, post("/api/fee-periods"), body).andExpect(status().isBadRequest());
        String id = create(admin, 2026, 4);
        for (var body : List.of(Map.of("feeTypeId", serviceId), Map.of("unitPrice", "1.00"), Map.of("feeTypeId", -1, "unitPrice", "1.00"),
                Map.of("feeTypeId", serviceId, "unitPrice", "1.00", "unit", "FIXED"), Map.of("feeTypeId", serviceId, "unitPrice", "1.00", "feeName", "Snapshot")))
            write(staff, post("/api/fee-periods/" + id + "/items"), body).andExpect(status().isBadRequest());
        add(admin, id, 999999999L, "1.00").andExpect(status().isNotFound());
        add(admin, "999999999", serviceId, "1.00").andExpect(status().isNotFound());
        write(admin, put(itemUrl(id, serviceId)), Map.of("unitPrice", "1.00")).andExpect(status().isNotFound());
        write(admin, put(itemUrl(id, serviceId)), Map.of("unitPrice", "1.00", "feeTypeId", managementId)).andExpect(status().isBadRequest());
        write(admin, post("/api/fee-periods/" + id + "/close"), Map.of("pricingLockedAt", "now")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/fee-periods/999999999").session(staff)).andExpect(status().isNotFound());
    }

    @Test void inactiveFeesBlockNewConfigurationButRetainAllHistoricalReadsAndReferences() throws Exception {
        String old = create(admin, 2026, 5), next = create(admin, 2026, 6);
        add(admin, old, serviceId, "10.25").andExpect(status().isCreated());
        fees.changeStatus(staffActor, serviceId, false);
        add(staff, next, serviceId, "10.50").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FEE_TYPE_INACTIVE"));
        write(admin, put(itemUrl(old, serviceId)), Map.of("unitPrice", "20.00")).andExpect(status().isConflict());
        fees.update(adminActor, serviceId, new UpdateFeeTypeRequest("Tên hiện tại", null));
        mvc.perform(get("/api/fee-periods/" + old).session(staff)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].feeName").value("Tên hiện tại"))
                .andExpect(jsonPath("$.items[0].unitPrice").value("10.25")).andExpect(jsonPath("$.items[0].feeActive").value(false));
        assertThatThrownBy(() -> jdbc.update("delete from fee_types where id=?", serviceId)).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        fees.changeStatus(adminActor, serviceId, true);
        add(admin, next, serviceId, "20.00").andExpect(status().isCreated());
    }

    @Test void closingIsIdempotentAndBlocksConfigurationWithoutDeletingOrImplyingPayment() throws Exception {
        long invoiceCount = jdbc.queryForObject("select count(*) from invoices", Long.class);
        String id = create(admin, 2026, 7);
        add(admin, id, serviceId, "12.00").andExpect(status().isCreated());
        add(admin,id,managementId,"5.00").andExpect(status().isCreated());
        pricing.lockForIssuance(adminActor,Long.valueOf(id));
        var first = mapper.readTree(write(staff, post("/api/fee-periods/" + id + "/close"), Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED")).andExpect(jsonPath("$.pricingLockedAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString());
        write(admin, post("/api/fee-periods/" + id + "/close"), Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.closedAt").value(first.get("closedAt").asText()));
        add(admin, id, managementId, "10.00").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FEE_PERIOD_CLOSED"));
        write(admin, put(itemUrl(id, serviceId)), Map.of("unitPrice", "99.00")).andExpect(status().isConflict());
        assertThatThrownBy(() -> pricing.lockForIssuance(adminActor, Long.valueOf(id))).hasMessage("Đợt thu phí đã kết thúc");
        mvc.perform(get(itemUrl(id, serviceId)).session(staff)).andExpect(status().isOk()).andExpect(jsonPath("$.unitPrice").value("12.00"));
        String empty = create(staff, 2026, 8);
        write(staff, post("/api/fee-periods/" + empty + "/close"), Map.of()).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select count(*) from invoices", Long.class)).isEqualTo(invoiceCount);
        assertThat(jdbc.queryForObject("select count(*) from information_schema.tables where table_schema=database() and table_name in ('payments','fee_settings')", Integer.class)).isZero();
    }

    @Test void internalPricingLockKeepsOpenPeriodAndPreventsBothAddsAndEdits() throws Exception {
        String id = create(admin, 2026, 9);
        add(admin, id, serviceId, "1.25").andExpect(status().isCreated());
        add(admin,id,managementId,"2.50").andExpect(status().isCreated());
        var locked = pricing.lockForIssuance(staffActor, Long.valueOf(id));
        assertThat(locked.period().pricingLockedAt()).isNotNull();
        assertThat(locked.period().status().name()).isEqualTo("OPEN");
        assertThat(pricing.lockForIssuance(adminActor, Long.valueOf(id)).period().pricingLockedAt()).isEqualTo(locked.period().pricingLockedAt());
        add(admin, id, managementId, "2.50").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FEE_PERIOD_PRICING_LOCKED"));
        write(admin, put(itemUrl(id, serviceId)), Map.of("unitPrice", "5.00")).andExpect(status().isConflict());
        String empty = create(admin, 2026, 10);
        assertThatThrownBy(() -> pricing.lockForIssuance(adminActor, Long.valueOf(empty))).hasMessage("Đợt thu phí chưa có đơn giá");
        assertThat(jdbc.queryForObject("select pricing_locked_at from fee_periods where id=?", java.sql.Timestamp.class, empty)).isNull();
        write(staff, post("/api/fee-periods/" + id + "/close"), Map.of()).andExpect(status().isOk()).andExpect(jsonPath("$.pricingLockedAt").isNotEmpty());
        // The internal future integration point has no administrative HTTP lock/unlock API.
        write(admin, post("/api/fee-periods/" + id + "/lock-pricing"), Map.of()).andExpect(status().isNotFound());
    }

    @Test void listsFiltersSearchesSortsAndPaginatesByCalendarWithoutStoredNames() throws Exception {
        String old = create(admin, 2025, 12); create(staff, 2026, 1); create(staff, 2026, 12);
        add(admin,old,serviceId,"1.00").andExpect(status().isCreated());add(admin,old,managementId,"2.00").andExpect(status().isCreated());pricing.lockForIssuance(adminActor,Long.valueOf(old));
        write(admin, post("/api/fee-periods/" + old + "/close"), Map.of()).andExpect(status().isOk());
        mvc.perform(get("/api/fee-periods").session(staff).param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].month").value(12)).andExpect(jsonPath("$.totalElements").value(3));
        mvc.perform(get("/api/fee-periods").session(admin).param("size", "1").param("page", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].month").value(1));
        for (String q : List.of("01/2026", "2026-01")) mvc.perform(get("/api/fee-periods").session(admin).param("q", q))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/fee-periods").session(staff).param("year", "2026").param("month", "12").param("status", "OPEN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/fee-periods").session(staff).param("status", "CLOSED").param("sort", "createdAt,asc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(old));
        for (var filter : List.of(Map.of("year", "0"), Map.of("month", "13"), Map.of("status", "PAID"), Map.of("size", "101"), Map.of("page", "-1"), Map.of("sort", "unitPrice,asc"), Map.of("q", "x".repeat(151)))) {
            var request = get("/api/fee-periods").session(admin); filter.forEach(request::param); mvc.perform(request).andExpect(status().isBadRequest());
        }
        for (String q : List.of("%", "_", "!")) mvc.perform(get("/api/fee-periods").session(admin).param("q", q))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test void deniesResidentAndGuestReadsWritesAndCsrfAndStaleServiceActors() throws Exception {
        String id = create(admin, 2026, 11);
        for (String path : List.of("/api/fee-periods", "/api/fee-periods/" + id, itemUrl(id, serviceId))) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).session(resident)).andExpect(status().isForbidden());
        }
        write(resident, post("/api/fee-periods"), Map.of("year", 2027, "month", 1)).andExpect(status().isForbidden());
        add(resident, id, serviceId, "1.00").andExpect(status().isForbidden());
        write(resident, put(itemUrl(id, serviceId)), Map.of("unitPrice", "1.00")).andExpect(status().isForbidden());
        write(resident, post("/api/fee-periods/" + id + "/close"), Map.of()).andExpect(status().isForbidden());
        mvc.perform(post("/api/fee-periods").session(admin).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        var stale = new SessionUser(adminActor.id(), adminActor.username(), adminActor.fullName(), adminActor.role(), adminActor.authVersion() + 1);
        assertThatThrownBy(() -> periods.create(stale, FeePeriodTestRequests.create(2027, 1))).hasMessageContaining("Thông tin đăng nhập đã thay đổi");
    }
}
