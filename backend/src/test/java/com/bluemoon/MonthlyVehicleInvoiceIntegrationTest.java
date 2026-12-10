package com.bluemoon;

import com.bluemoon.modules.vehicle.service.VehicleService;
import com.bluemoon.modules.vehicle.dto.VehicleRequest;
import com.bluemoon.modules.vehicle.entity.VehicleType;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import com.bluemoon.common.exception.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.*;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
@Transactional
class MonthlyVehicleInvoiceIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired VehicleService service;
    @Autowired UserRepository users;
    @Autowired EntityManager em;
    MockHttpSession admin, staff, resident;
    @BeforeEach void setup() throws Exception {
        jdbc.execute((ConnectionCallback<Void>) c -> { InvoiceTestFixtures.seed(c); return null; });
        jdbc.update("UPDATE users SET password_hash=? WHERE id=100003", encoder.encode("Resident-Test-Only-2026"));
        jdbc.update("INSERT INTO residents(household_id,full_name,birth_date,gender,identity_number,relationship,active,created_at,updated_at) VALUES(100002,'Nguyen Vehicle Head','1980-01-01','MALE','099999100002','HEAD',TRUE,NOW(6),NOW(6))");
        admin = login("test_admin", "Admin-Test-Only-2026");
        staff = login("test_staff", "Staff-Test-Only-2026");
        resident = login("invoice_new", "Resident-Test-Only-2026");
    }
    MockHttpSession login(String username, String password) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession();
        var csrf = mapper.readTree(result.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session).header(csrf.get("headerName").asText(), csrf.get("token").asText())
            .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("username",username,"password",password))))
            .andExpect(status().isOk());
        return session;
    }
    ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        var csrf = mapper.readTree(mvc.perform(get("/api/auth/csrf").session(session)).andReturn().getResponse().getContentAsString());
        return mvc.perform(request.session(session).header(csrf.get("headerName").asText(),csrf.get("token").asText())
            .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)));
    }
    Map<String,Object> body(String plate) {
        return Map.of("householdId",100002,"licensePlate",plate,"vehicleType","MOTORBIKE","startDate","2026-12-01");
    }
    String create() throws Exception {
        return mapper.readTree(write(staff, post("/api/vehicles"), body("29a-123.45")).andExpect(status().isCreated())
            .andExpect(jsonPath("$.licensePlate").value("29A12345")).andReturn().getResponse().getContentAsString()).get("id").asText();
    }


    @Autowired com.bluemoon.modules.household.service.HouseholdService households;
    @Autowired com.bluemoon.modules.vehicle.repository.VehicleRepository vehicleRecords;
    @Autowired com.bluemoon.modules.vehicle.repository.ParkingRegistrationRepository parking;
    @Autowired com.bluemoon.modules.fee.service.FeePeriodService periods;
    @Autowired com.bluemoon.modules.invoice.service.InvoiceCalculationService calculator;
    @Autowired com.bluemoon.modules.invoice.service.InvoiceIssuanceService issuance;
    @Autowired com.bluemoon.modules.household.service.ResidenceEventService residenceEvents;
    @Autowired com.bluemoon.modules.receipt.service.CashPaymentService cash;
    SessionUser actor() { return SessionUser.from(users.findByUsername("test_admin").orElseThrow()); }
    long fee(String code) { return jdbc.queryForObject("select id from fee_types where code=?",Long.class,code); }
    long addVehicle(String plate, VehicleType type, String start) {
        return Long.parseLong(service.create(actor(),new VehicleRequest(100002L,plate,type,LocalDate.parse(start))).id());
    }
    void preparePrices() {
        long head=jdbc.queryForObject("select id from residents where household_id=100002 and relationship='HEAD' and active=1",Long.class);
        residenceEvents.record(head,100002L,100001L,"MOVE_IN",LocalDate.parse("2026-01-02"),"Test intake",Map.of(),
            Map.of("householdId",100002,"apartmentId",100001,"userId",100003,"representative",Map.of("residentId",head,"relationship","HEAD")),100001L);
        jdbc.update("update fee_periods set year=2026,month=11 where id=100001");
        jdbc.update("insert into period_fee_items(fee_period_id,fee_type_id,unit_price) values(100001,100002,7000)");
        periods.addItem(actor(),100001L,new com.bluemoon.modules.fee.dto.AddPeriodFeeItemRequest(fee("PARKING_MOTORBIKE"),new java.math.BigDecimal("70000")));
        periods.addItem(actor(),100001L,new com.bluemoon.modules.fee.dto.AddPeriodFeeItemRequest(fee("PARKING_CAR"),new java.math.BigDecimal("1200000")));
        em.flush(); em.clear();
    }
    void monthVehicles() {
        long a=addVehicle("29A11111",VehicleType.MOTORBIKE,"2026-11-01");
        service.stop(actor(),a,LocalDate.parse("2026-11-05"));
        service.registerAgain(actor(),a,new VehicleRequest(100002L,"29A11111",VehicleType.MOTORBIKE,LocalDate.parse("2026-11-15")));
        service.stop(actor(),a,LocalDate.parse("2026-11-16"));
        long b=addVehicle("29A22222",VehicleType.MOTORBIKE,"2026-11-30");
        service.stop(actor(),b,LocalDate.parse("2026-12-01"));
        long car=addVehicle("30A33333",VehicleType.CAR,"2026-11-01");
        service.stop(actor(),car,LocalDate.parse("2026-11-01"));
        long old=addVehicle("29A44444",VehicleType.MOTORBIKE,"2026-10-01");
        service.stop(actor(),old,LocalDate.parse("2026-10-31"));
        addVehicle("29A55555",VehicleType.MOTORBIKE,"2026-12-01");

    }
    @Autowired com.bluemoon.modules.fee.service.FeePeriodCollectionService collection;
    @Autowired com.bluemoon.modules.invoice.service.PeriodPayerChoiceService payerChoices;
    void monthly() {
        preparePrices();
        jdbc.update("update fee_periods set billing_version=2 where id=100001");
        jdbc.update("update households set move_out_date='2026-10-31' where id=100003");
        em.clear();
    }
    void twoHouseholds() {
        monthly();
        jdbc.update("update households set move_out_date='2026-11-15' where id=100001");
        jdbc.update("update households set move_in_date='2026-11-16' where id=100002");
        jdbc.update("update residence_events set effective_date='2026-11-16' where household_id=100002 and event_type='MOVE_IN'");
        residenceEvents.record(100001L,100001L,100001L,"MOVE_IN",LocalDate.parse("2020-01-01"),"Test",Map.of(),
            Map.of("householdId",100001,"apartmentId",100001,"userId",100002,"representative",Map.of("residentId",100001,"relationship","HEAD")),100001L);
        // Old household parking ended before collection; it still owes the November fee.
        jdbc.update("insert into vehicles(id,household_id,license_plate,vehicle_type) values(100090,100001,'29AOLD01','MOTORBIKE')");
        jdbc.update("insert into parking_registrations(vehicle_id,household_id,license_plate,vehicle_type,start_date,end_date,status) values(100090,100001,'29AOLD01','MOTORBIKE','2026-11-01','2026-11-15','INACTIVE')");
        service.create(actor(),new VehicleRequest(100002L,"30ANEW01",VehicleType.CAR,LocalDate.parse("2026-11-16")));
        em.flush();em.clear();
    }
    @Test void monthlySnapshotsDeduplicateRegistrationAndIgnoreCurrentStatus() throws Exception {
        monthly(); monthVehicles();em.flush();em.clear();
        var result=collection.start(actor(),100001L);
        assertThat(result.invoiceCount()).isEqualTo(1);
        assertThat(result.skippedApartmentCount()).isEqualTo(1);
        assertThat(result.totalAmount()).isEqualByComparingTo("2300000");
        long id=jdbc.queryForObject("select id from invoices where fee_period_id=100001",Long.class);
        String before=jdbc.queryForObject("select vehicles_snapshot from invoice_items where invoice_id=? and fee_type_id=?",String.class,id,fee("PARKING_MOTORBIKE"));
        assertThat(mapper.readTree(before)).hasSize(2);
        long vehicle=mapper.readTree(before).get(0).get("vehicleId").asLong();
        jdbc.update("update vehicles set license_plate='29ACHANGED' where id=?",vehicle);
        jdbc.update("update parking_registrations set license_plate='29ACHANGED' where vehicle_id=?",vehicle);
        assertThat(collection.start(actor(),100001L)).isEqualTo(result);
        assertThat(jdbc.queryForObject("select count(*) from invoices where fee_period_id=100001",Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select vehicles_snapshot from invoice_items where invoice_id=? and fee_type_id=?",String.class,id,fee("PARKING_MOTORBIKE"))).isEqualTo(before);
        em.clear();
        mvc.perform(get("/api/invoices/"+id).session(admin)).andExpect(status().isOk()).andExpect(jsonPath("$.items[?(@.unitSnapshot == 'VND/VEHICLE/MONTH')].vehiclesSnapshot").isNotEmpty());
    }
    @Test void oldAndNewHouseholdsGetSeparateParkingDebtAndOnlyOneCommonCharge() {
        twoHouseholds();
        var check=payerChoices.check(actor(),100001L);
        assertThat(check.issues()).hasSize(1);
        assertThat(check.issues().get(0).options()).extracting(o->o.householdId()).containsExactly(100001L,100002L);
        var result=collection.start(actor(),100001L,java.util.List.of(new com.bluemoon.modules.fee.dto.StartFeePeriodRequest.PayerChoice(100001L,"100002:100003")));
        assertThat(result.invoiceCount()).isEqualTo(2);
        assertThat(result.skippedApartmentCount()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select total_amount from invoices where fee_period_id=100001 and household_id=100001",java.math.BigDecimal.class)).isEqualByComparingTo("70000");
        assertThat(jdbc.queryForObject("select total_amount from invoices where fee_period_id=100001 and household_id=100002",java.math.BigDecimal.class)).isEqualByComparingTo("2160000");
        assertThat(jdbc.queryForObject("select responsible_user_id from invoices where fee_period_id=100001 and household_id=100001",Long.class)).isEqualTo(100002L);
        assertThat(jdbc.queryForObject("select count(*) from invoice_items ii join invoices i on i.id=ii.invoice_id where i.fee_period_id=100001 and ii.calculation_method_snapshot='BY_AREA'",Integer.class)).isEqualTo(2);
        assertThat(collection.start(actor(),100001L)).isEqualTo(result);
    }
    @Test void multiHouseholdMonthRequiresExplicitCommonPayerConfirmation() {
        twoHouseholds();
        assertThatThrownBy(()->payerChoices.commonPayer(actor(),100001L,100001L)).isInstanceOfSatisfying(BusinessException.class,e->assertThat(e.code()).isEqualTo("MONTHLY_COMMON_PAYER_REQUIRED"));
        assertThat(jdbc.queryForObject("select count(*) from invoices where fee_period_id=100001",Integer.class)).isZero();
    }
    @Test void newPeriodsHaveMonthlyVersionAndRejectDeadlineInsideServiceMonth() throws Exception {
        write(admin,post("/api/fee-periods"),Map.of("year",2028,"month",11,"name","Monthly November","dueDate","2028-12-10","expectedEndDate","2028-12-20"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.serviceMonth").value("2028-11"));
        assertThat(jdbc.queryForObject("select billing_version from fee_periods where year=2028 and month=11",Integer.class)).isEqualTo(2);
        write(admin,post("/api/fee-periods"),Map.of("year",2028,"month",10,"name","Invalid deadline","dueDate","2028-10-10","expectedEndDate","2028-10-20")).andExpect(status().isBadRequest());
    }
    @Test void previewEndpointEnforcesManagementAuthorization() throws Exception {
        monthly();
        mvc.perform(get("/api/fee-periods/100001/payer-check").session(resident)).andExpect(status().isForbidden());
        mvc.perform(get("/api/fee-periods/100001/payer-check").session(admin)).andExpect(status().isOk());
    }
}
