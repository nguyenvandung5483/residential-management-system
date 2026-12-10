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
class VehicleHouseholdFeeIntegrationTest {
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
        service.create(actor(),new VehicleRequest(100003L,"30A66666",VehicleType.CAR,LocalDate.parse("2026-11-01")));
    }
    @Test void defaultsHaveCorrectMethodUnitAndPrices() throws Exception {
        for (String code:new String[]{"PARKING_MOTORBIKE","PARKING_CAR"}) {
            mvc.perform(get("/api/fee-types/"+fee(code)).session(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.calculationMethod").value("BY_VEHICLE"))
                .andExpect(jsonPath("$.unit").value("VND/VEHICLE/MONTH"))
                .andExpect(jsonPath("$.defaultUnitPrice").value(code.equals("PARKING_MOTORBIKE")?"70000.00":"1200000.00"));
        }
        write(resident,post("/api/fee-periods/100001/items"),Map.of("feeTypeId",fee("PARKING_CAR"),"unitPrice",1200000)).andExpect(status().isForbidden());
    }
    @Test void billsAnyDayInServiceMonthOncePerPlateAndKeepsAreaCalculation() {
        preparePrices(); monthVehicles(); em.flush(); em.clear();
        var draft=calculator.calculate(actor(),100001L,100001L,java.time.Instant.parse("2026-12-05T00:00:00Z"));
        assertThat(draft.items()).hasSize(4);
        var bike=draft.items().stream().filter(i->i.feeTypeId().equals(fee("PARKING_MOTORBIKE"))).findFirst().orElseThrow();
        var car=draft.items().stream().filter(i->i.feeTypeId().equals(fee("PARKING_CAR"))).findFirst().orElseThrow();
        assertThat(bike.quantitySnapshot()).isEqualByComparingTo("2");
        assertThat(bike.areaSnapshot()).isEqualByComparingTo("80");
        assertThat(bike.amount()).isEqualByComparingTo("140000");
        assertThat(car.quantitySnapshot()).isEqualByComparingTo("1");
        assertThat(car.amount()).isEqualByComparingTo("1200000");
        assertThat(draft.totalAmount()).isEqualByComparingTo("2300000");
    }
    @Test void issuanceSnapshotsQuantityAndLocksTariffsWhileCollectionDatesStayIndependent() throws Exception {
        preparePrices(); monthVehicles();
        periods.updateItem(actor(),100001L,fee("PARKING_CAR"),new java.math.BigDecimal("1300000"));
        var invoice=issuance.issueApartment(actor(),100001L,100001L).orElseThrow(); em.flush(); em.clear();
        assertThat(jdbc.queryForObject("select quantity_snapshot from invoice_items where invoice_id=? and fee_type_id=?",java.math.BigDecimal.class,invoice.getId(),fee("PARKING_MOTORBIKE"))).isEqualByComparingTo("2");
        assertThat(jdbc.queryForObject("select calculation_method_snapshot from invoice_items where invoice_id=? and fee_type_id=?",String.class,invoice.getId(),fee("PARKING_CAR"))).isEqualTo("BY_VEHICLE");
        assertThat(invoice.getTotalAmount()).isEqualByComparingTo("2400000");
        mvc.perform(get("/api/fee-periods/100001").session(admin)).andExpect(jsonPath("$.period.serviceMonth").value("2026-11"))
            .andExpect(jsonPath("$.period.dueDate").value("2027-01-20")).andExpect(jsonPath("$.period.pricingLockedAt").isNotEmpty());
        cash.collect(actor(),invoice.getId(),new com.bluemoon.modules.receipt.dto.CashPaymentRequest("vehicle-tariff-test",true));
        em.flush();
        var frozen=mapper.readTree(jdbc.queryForObject("select items_snapshot from receipts where invoice_id=?",String.class,invoice.getId()));
        assertThat(frozen).anySatisfy(line -> {
            assertThat(line.get("unit").asText()).isEqualTo("VND/VEHICLE/MONTH");
            assertThat(line.get("quantity").asText()).isEqualTo("2.00");
        });
        write(admin,put("/api/fee-periods/100001/items/"+fee("PARKING_CAR")),Map.of("unitPrice",1400000)).andExpect(status().isConflict());
    }
    @Test void noVehiclesProducesNoVehicleLines() {
        preparePrices();
        var draft=calculator.calculate(actor(),100001L,100001L,java.time.Instant.parse("2026-12-05T00:00:00Z"));
        assertThat(draft.items()).hasSize(2);
        assertThat(draft.totalAmount()).isEqualByComparingTo("960000");
    }
    @Test void householdMoveOutEndsAllActiveParkingAndPreservesIssuedDebtAndOldHistory() {
        preparePrices();
        long active=addVehicle("30A77777",VehicleType.CAR,"2026-12-01");
        long activeBike=addVehicle("29A77777",VehicleType.MOTORBIKE,"2026-12-02");
        long inactive=addVehicle("29A88888",VehicleType.MOTORBIKE,"2026-11-01");
        service.stop(actor(),inactive,LocalDate.parse("2026-11-03"));
        var invoice=issuance.issueApartment(actor(),100001L,100001L).orElseThrow();
        em.flush();
        var before=jdbc.queryForMap("select * from invoices where id=?",invoice.getId());
        var old=jdbc.queryForMap("select * from parking_registrations where vehicle_id=?",inactive);
        households.moveOut(actor(),100002L,new com.bluemoon.modules.household.dto.MoveOutHouseholdRequest(LocalDate.parse("2026-12-05"),"Chuyển đi"));
        em.flush(); em.clear();
        var p=parking.findFirstByVehicleIdOrderByIdDesc(active).orElseThrow();
        assertThat(p.getStatus()).isEqualTo(com.bluemoon.modules.vehicle.entity.ParkingStatus.INACTIVE);
        assertThat(p.getEndDate()).isEqualTo(LocalDate.parse("2026-12-05"));
        assertThat(parking.findFirstByVehicleIdOrderByIdDesc(activeBike).orElseThrow().getEndDate()).isEqualTo(LocalDate.parse("2026-12-05"));
        assertThat(jdbc.queryForObject("select count(*) from parking_registrations where household_id=100002 and status='ACTIVE'",Integer.class)).isZero();
        assertThat(jdbc.queryForMap("select * from invoices where id=?",invoice.getId())).isEqualTo(before);
        assertThat(jdbc.queryForMap("select * from parking_registrations where vehicle_id=?",inactive)).isEqualTo(old);
        var newHouse=households.create(actor(),new com.bluemoon.modules.household.dto.CreateHouseholdRequest(100001L,LocalDate.parse("2026-12-06"),null,
            new com.bluemoon.modules.household.dto.CreateHouseholdRequest.RepresentativeInput("New household",LocalDate.parse("1980-01-01"),com.bluemoon.modules.resident.entity.Gender.MALE,null,"099999100009",null),
            new com.bluemoon.modules.household.dto.CreateHouseholdRequest.AccountInput("vehicle_new_house","Test-Only-2026",null)));
        assertThat(vehicleRecords.findByHouseholdIdOrderByIdDesc(Long.parseLong(newHouse.id()))).isEmpty();
        assertThat(vehicleRecords.findById(active).orElseThrow().getHousehold().getId()).isEqualTo(100002L);
    }
    @Test void invalidBackdatedMoveOutRollsBackHouseholdAccountAndParking() {
        long id=addVehicle("30A77777",VehicleType.CAR,"2026-12-05");
        assertThatThrownBy(()->households.moveOut(actor(),100002L,new com.bluemoon.modules.household.dto.MoveOutHouseholdRequest(LocalDate.parse("2026-12-03"),"Chuyển đi")))
            .isInstanceOfSatisfying(BusinessException.class,e->assertThat(e.code()).isEqualTo("MOVE_OUT_BEFORE_PARKING"));
        em.clear();
        assertThat(jdbc.queryForObject("select move_out_date from households where id=100002",java.sql.Date.class)).isNull();
        assertThat(jdbc.queryForObject("select active from users where id=100003",Boolean.class)).isTrue();
        assertThat(parking.findFirstByVehicleIdOrderByIdDesc(id).orElseThrow().getStatus()).isEqualTo(com.bluemoon.modules.vehicle.entity.ParkingStatus.ACTIVE);
    }
    @Test void changeHeadKeepsVehicleHouseholdAndParkingIntact() {
        preparePrices();
        long id=addVehicle("30A77777",VehicleType.CAR,"2026-12-01"); em.flush();
        var invoice=issuance.issueApartment(actor(),100001L,100001L).orElseThrow(); em.flush();
        var debt=jdbc.queryForMap("select * from invoices where id=?",invoice.getId());
        var before=jdbc.queryForMap("select * from parking_registrations where vehicle_id=?",id);
        jdbc.update("insert into residents(id,household_id,full_name,birth_date,gender,identity_number,relationship,active,created_at,updated_at) values(100009,100002,'Next Head','1990-01-01','MALE','099999100009','Con',true,NOW(6),NOW(6))");
        households.changeRepresentative(actor(),100002L,new com.bluemoon.modules.household.dto.ChangeRepresentativeRequest(100009L,
            new com.bluemoon.modules.household.dto.CreateHouseholdRequest.AccountInput("vehicle_next_head","Test-Only-2026",null),false,"Thành viên",LocalDate.parse("2026-12-03"),"Đổi chủ hộ"));
        em.flush(); em.clear();
        assertThat(vehicleRecords.findById(id).orElseThrow().getHousehold().getId()).isEqualTo(100002L);
        assertThat(jdbc.queryForMap("select * from parking_registrations where vehicle_id=?",id)).isEqualTo(before);
        assertThat(jdbc.queryForObject("select user_id from households where id=100002",Long.class)).isNotEqualTo(100003L);
        assertThat(jdbc.queryForMap("select * from invoices where id=?",invoice.getId())).isEqualTo(debt);
    }

}
