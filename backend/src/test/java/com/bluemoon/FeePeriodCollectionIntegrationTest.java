package com.bluemoon;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.household.dto.*;
import com.bluemoon.modules.household.service.HouseholdService;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.assertj.core.api.Assertions.*;

@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
@SpringBootTest
@ActiveProfiles({"dev","test"})
@ContextConfiguration(initializers=TestDatabaseGuard.class)
class FeePeriodCollectionIntegrationTest {
    @Autowired com.bluemoon.modules.billing.service.BillingService billing;
    @Autowired com.bluemoon.modules.donation.service.DonationCampaignService campaigns;
    @Test @Transactional
    void residentCanSeeStartedPeriodInvoiceAndSepayQrWithoutAccessToManagementList() throws Exception {
        collection.start(admin, periodId);
        var resident = login(users.findById(residentUserId).orElseThrow().getUsername(), "Test-Only-2026");
        var response = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/billing/invoices/my").session(resident))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()).andReturn();
        var rows = mapper.readTree(response.getResponse().getContentAsString());
        com.fasterxml.jackson.databind.JsonNode own = null;
        for (var row : rows) if (row.get("feePeriodId").asLong() == periodId) own = row;
        assertThat(own).isNotNull();
        assertThat(own.get("apartmentId").asLong()).isEqualTo(apartmentId);
        assertThat(own.get("paymentCode").asText()).isEqualTo("BM" + periodId + "H" + fixtureHousehold.id());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/billing/invoices/" + own.get("id").asText() + "/qr").session(resident))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.paymentCode").value(own.get("paymentCode").asText()));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/billing/invoices").session(resident))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
        String bankReference = "integration-" + UUID.randomUUID();
        billing.processIncomingTransfer(bankReference, own.get("paymentCode").asText(), new BigDecimal(own.get("totalAmount").asText()));
        billing.processIncomingTransfer(bankReference, own.get("paymentCode").asText(), new BigDecimal(own.get("totalAmount").asText()));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/receipts").param("invoiceId", own.get("id").asText()).session(resident))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.totalElements").value(1));
        var today = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        var campaign = campaigns.create(admin, new com.bluemoon.modules.donation.dto.CampaignRequest(
                "Integration donation", "Verify merged donation receipts", today, today.plusDays(2)));
        var donation = campaigns.donate(admin, Long.valueOf(campaign.id()),
                new com.bluemoon.modules.donation.dto.DonationRequest(Long.valueOf(fixtureHousehold.id()), 100000L, null));
        assertThat(donation.receiptType()).isEqualTo("DONATION");
        assertThat(donation.amount()).isEqualTo(100000L);
    }
    private static final AtomicLong IDS=new AtomicLong(920000000000L);
    private final List<Long> fixtureApartments=new ArrayList<>(), fixturePeriods=new ArrayList<>(), fixtureUsers=new ArrayList<>(), fixtureFees=new ArrayList<>();
    @Autowired com.bluemoon.modules.invoice.service.InvoiceIssuanceService issuance;
    @Autowired com.bluemoon.modules.invoice.service.InvoiceResponsibilityService responsibility;
    @Test @Transactional void startsWithChosenHouseholdWithoutChangingResidenceHistory() {
        var today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        jdbc.update("UPDATE households SET move_in_date=? WHERE id=?",today,Long.valueOf(fixtureHousehold.id()));
        jdbc.update("UPDATE residence_events SET effective_date=?,effective_at=NULL WHERE household_id=? AND event_type='MOVE_IN'",today,Long.valueOf(fixtureHousehold.id()));
        var option=responsibility.choices(admin,apartmentId,Instant.now()).stream().filter(o->o.householdId()!=null).findFirst().orElseThrow();
        var result=collection.start(admin,periodId,List.of(new com.bluemoon.modules.fee.dto.StartFeePeriodRequest.PayerChoice(apartmentId,option.key())));
        assertThat(jdbc.queryForObject("SELECT responsible_user_id FROM invoices WHERE fee_period_id=? AND apartment_id=?",Long.class,periodId,apartmentId)).isEqualTo(residentUserId);
        assertThat(jdbc.queryForObject("SELECT confirmed_by FROM fee_period_payer_choices WHERE fee_period_id=? AND apartment_id=?",Long.class,periodId,apartmentId)).isEqualTo(admin.id());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM residence_events WHERE household_id=? AND effective_at IS NOT NULL",Long.class,Long.valueOf(fixtureHousehold.id()))).isZero();
        assertThat(collection.start(admin,periodId)).isEqualTo(result);
    }
    @Test @Transactional void chosenVacancySkipsApartmentForThisPeriod() {
        var today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        jdbc.update("UPDATE households SET move_in_date=? WHERE id=?",today,Long.valueOf(fixtureHousehold.id()));
        jdbc.update("UPDATE residence_events SET effective_date=?,effective_at=NULL WHERE household_id=? AND event_type='MOVE_IN'",today,Long.valueOf(fixtureHousehold.id()));
        collection.start(admin,periodId,List.of(new com.bluemoon.modules.fee.dto.StartFeePeriodRequest.PayerChoice(apartmentId,"VACANT")));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM invoices WHERE fee_period_id=? AND apartment_id=?",Long.class,periodId,apartmentId)).isZero();
    }
    @Test @Transactional void rejectsPayerOutsideTheApartmentsAllowedChoices() {
        assertThatThrownBy(()->collection.start(admin,periodId,List.of(new com.bluemoon.modules.fee.dto.StartFeePeriodRequest.PayerChoice(apartmentId,"999:999"))))
                .isInstanceOf(BusinessException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM fee_period_payer_choices WHERE fee_period_id=?",Long.class,periodId)).isZero();
        assertRolledBack();
    }
    @Autowired org.springframework.transaction.PlatformTransactionManager manager;
    <T> T tx(java.util.function.Supplier<T> action) {
        return new org.springframework.transaction.support.TransactionTemplate(manager).execute(status -> action.get());
    }
    @Autowired com.bluemoon.modules.fee.service.FeePeriodCollectionService collection;
    @Autowired com.bluemoon.modules.fee.service.FeePeriodService periods;
    @Autowired com.bluemoon.modules.fee.service.FeePeriodTimingService timing;
    @Autowired com.bluemoon.modules.invoice.service.PaymentNotificationService notifications;
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper mapper;
    @Autowired HouseholdService households;
    @Autowired ApartmentRepository apartments;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    HouseholdDetailResponse fixtureHousehold;
    SessionUser admin; Long apartmentId; Long periodId; Long residentUserId; Long serviceFeeId; Long managementFeeId;
    @BeforeEach void setup(){ tx(() -> {
        admin=SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        var a=new Apartment();a.update("CALC-"+IDS.incrementAndGet(),1,new BigDecimal("80.00"));apartmentId=apartments.saveAndFlush(a).getId();
        fixtureApartments.add(apartmentId);
        periodId=IDS.incrementAndGet();
        fixturePeriods.add(periodId);
        jdbc.update("INSERT INTO fee_types(id,code,name,calculation_method,active,created_at,updated_at) VALUES(?, 'SERVICE','Phí dịch vụ','BY_AREA',true,NOW(6),NOW(6)),(?, 'MANAGEMENT','Phí quản lý','BY_AREA',true,NOW(6),NOW(6)) ON DUPLICATE KEY UPDATE id=id",periodId+1,periodId+2);
        serviceFeeId=jdbc.queryForObject("SELECT id FROM fee_types WHERE code='SERVICE'",Long.class);
        managementFeeId=jdbc.queryForObject("SELECT id FROM fee_types WHERE code='MANAGEMENT'",Long.class);
        if(serviceFeeId.equals(periodId+1))fixtureFees.add(serviceFeeId);
        if(managementFeeId.equals(periodId+2))fixtureFees.add(managementFeeId);
        jdbc.update("INSERT INTO fee_periods(id,year,month,name,created_by,due_date,expected_end_date) VALUES(?, ?,1,'Calculation fixture',?,'2027-01-20','2027-01-31')",periodId,3000+(int)(periodId%1000),admin.id());
        var h=households.create(admin,new CreateHouseholdRequest(apartmentId,LocalDate.of(2026,1,1),null,
                new CreateHouseholdRequest.RepresentativeInput("Snapshot head",LocalDate.of(1980,1,1),Gender.MALE,null,Long.toString(IDS.incrementAndGet()),null),
                new CreateHouseholdRequest.AccountInput("calc_"+IDS.incrementAndGet(),"Test-Only-2026",null),List.of(new CreateHouseholdRequest.MemberInput("Next head",LocalDate.of(1985,1,1),Gender.FEMALE,"Member",Long.toString(IDS.incrementAndGet()),null))));
        jdbc.update("INSERT INTO period_fee_items(fee_period_id,fee_type_id,unit,unit_price,applicable,created_at) VALUES(?,?, 'VND/M2/MONTH',5000.00,true,NOW(6)),(?,?, 'VND/M2/MONTH',7000.00,true,NOW(6))",periodId,serviceFeeId,periodId,managementFeeId);
        fixtureHousehold=h;
        residentUserId=Long.valueOf(h.account().id());
        fixtureUsers.add(residentUserId);
        em.clear();
        return null; });
    }
    void code(String expected,Runnable action){assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,e->assertThat(e.code()).isEqualTo(expected));}

    @AfterEach void cleanFixtures() {
        if(org.springframework.test.context.transaction.TestTransaction.isActive()) return; // rolled back by Spring
        tx(()->{
            for(Long id:fixturePeriods) {
                jdbc.update("DELETE FROM payment_notifications WHERE invoice_id IN (SELECT id FROM invoices WHERE fee_period_id=?)",id);
                jdbc.update("DELETE FROM fee_period_start_results WHERE fee_period_id=?",id);
                jdbc.update("DELETE FROM fee_period_timing_changes WHERE fee_period_id=?",id);
                jdbc.update("DELETE FROM invoice_items WHERE invoice_id IN (SELECT id FROM invoices WHERE fee_period_id=?)",id);
                jdbc.update("DELETE FROM invoices WHERE fee_period_id=?",id);
                jdbc.update("DELETE FROM period_fee_items WHERE fee_period_id=?",id);
                jdbc.update("DELETE FROM fee_periods WHERE id=?",id);
            }
            for(Long id:fixtureApartments) {
                jdbc.update("DELETE FROM parking_registrations WHERE household_id IN (SELECT id FROM households WHERE apartment_id=?)",id);
                jdbc.update("DELETE FROM vehicles WHERE household_id IN (SELECT id FROM households WHERE apartment_id=?)",id);
                jdbc.update("DELETE FROM residence_events WHERE apartment_id=?",id);
                jdbc.update("DELETE FROM residence_registrations WHERE household_id IN (SELECT id FROM households WHERE apartment_id=?)",id);
                jdbc.update("DELETE FROM residents WHERE household_id IN (SELECT id FROM households WHERE apartment_id=?)",id);
                jdbc.update("DELETE FROM households WHERE apartment_id=?",id);
                jdbc.update("DELETE FROM apartments WHERE id=?",id);
            }
            for(Long id:fixtureUsers)jdbc.update("DELETE FROM users WHERE id=?",id);
            for(Long id:fixtureFees)jdbc.update("DELETE FROM fee_types WHERE id=?",id);
            return null;
        });
    }
    void started() {
        jdbc.update("UPDATE fee_periods SET collection_started_at='2026-01-10 05:00:00',pricing_locked_at='2026-01-10 05:00:00' WHERE id=?",periodId);
    }
    long count(String table) { return jdbc.queryForObject("SELECT COUNT(*) FROM "+table+" WHERE "+(table.equals("invoices")?"fee_period_id":"invoice_id IN (SELECT id FROM invoices WHERE fee_period_id")+"=?"+(table.equals("invoices")?"":")"),Long.class,periodId); }

    org.springframework.mock.web.MockHttpSession login(String username,String password) throws Exception {
        var r=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/auth/csrf")).andReturn();
        var session=(org.springframework.mock.web.MockHttpSession)r.getRequest().getSession();
        var csrf=mapper.readTree(r.getResponse().getContentAsString());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/login").session(session)
                .header(csrf.get("headerName").asText(),csrf.get("token").asText())
                .contentType("application/json").content(mapper.writeValueAsString(Map.of("username",username,"password",password))))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        return session;
    }
    org.springframework.test.web.servlet.ResultActions api(org.springframework.mock.web.MockHttpSession session,String body) throws Exception {
        var r=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/auth/csrf").session(session)).andReturn();
        var csrf=mapper.readTree(r.getResponse().getContentAsString());
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/fee-periods/"+periodId+"/start")
                .session(session).header(csrf.get("headerName").asText(),csrf.get("token").asText()).contentType("application/json").content(body));
    }
    void assertRolledBack() {
        assertThat(count("invoices")).isZero();assertThat(count("invoice_items")).isZero();assertThat(count("payment_notifications")).isZero();
        assertThat(jdbc.queryForObject("SELECT collection_started_at FROM fee_periods WHERE id=?",java.sql.Timestamp.class,periodId)).isNull();
        assertThat(jdbc.queryForObject("SELECT pricing_locked_at FROM fee_periods WHERE id=?",java.sql.Timestamp.class,periodId)).isNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM fee_period_start_results WHERE fee_period_id=?",Long.class,periodId)).isZero();
    }
    @Test void startApiIssuesAndNotifiesWithStableResponseOnRetry() throws Exception {
        var vacant=new Apartment();vacant.update("EMPTY-"+IDS.incrementAndGet(),1,new BigDecimal("80"));
        fixtureApartments.add(apartments.saveAndFlush(vacant).getId());
        var staff=login("test_staff","Staff-Test-Only-2026");
        var first=api(staff,"{}").andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.invoiceCount").value(1))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.skippedApartmentCount").value(1))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.totalAmount").value("960000")).andReturn();
        var data=mapper.readTree(first.getResponse().getContentAsString());assertThat(data.get("collectionStartedAt").asText()).isNotBlank();
        var notification=jdbc.queryForMap("SELECT n.* FROM payment_notifications n JOIN invoices i ON i.id=n.invoice_id WHERE i.fee_period_id=?",periodId);
        assertThat(((Number)notification.get("recipient_user_id")).longValue()).isEqualTo(residentUserId);
        assertThat(notification.get("period_name")).isEqualTo("Calculation fixture");
        assertThat(notification.get("amount").toString()).isEqualTo("960000");
        assertThat(notification.get("message").toString()).contains("Calculation fixture",notification.get("invoice_no").toString(),"960000","2027-01-20");
        assertThat(notification.get("due_date").toString()).isEqualTo("2027-01-20");
        var originalNotifications=jdbc.queryForList("SELECT * FROM payment_notifications");
        var changed=households.changeRepresentative(admin,Long.valueOf(fixtureHousehold.id()),new ChangeRepresentativeRequest(
                Long.valueOf(fixtureHousehold.members().get(1).id()),new CreateHouseholdRequest.AccountInput("started_next_"+IDS.incrementAndGet(),"Test-Only-2026",null),
                false,"Member",LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")),"Change after start"));
        fixtureUsers.add(Long.valueOf(changed.account().id()));
        var later=new Apartment();later.update("LATER-"+IDS.incrementAndGet(),1,new BigDecimal("80"));fixtureApartments.add(apartments.saveAndFlush(later).getId());
        var second=api(staff,"{}").andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()).andReturn();
        assertThat(mapper.readTree(second.getResponse().getContentAsString())).isEqualTo(data);
        assertThat(jdbc.queryForList("SELECT * FROM payment_notifications")).isEqualTo(originalNotifications);
        assertThat(count("invoices")).isEqualTo(1);assertThat(count("payment_notifications")).isEqualTo(1);
    }
    @Test void missingFeesAndClosedFailViaApiAndNoWrites() throws Exception {
        var adminSession=login("test_admin","Admin-Test-Only-2026");
        jdbc.update("UPDATE period_fee_items SET applicable=false WHERE fee_period_id=? AND fee_type_id=?",periodId,managementFeeId);
        api(adminSession,"{}").andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isUnprocessableEntity())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("FEE_PERIOD_PRICING_INCOMPLETE"));
        assertRolledBack();
        jdbc.update("UPDATE fee_periods SET status='CLOSED',closed_at=NOW(6) WHERE id=?",periodId);
        api(adminSession,"{}").andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isConflict())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("FEE_PERIOD_CLOSED"));
    }
    @Test void permissionsCsrfAndUnknownFieldsAreEnforced() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/fee-periods/"+periodId+"/start")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isUnauthorized());
        var resident=login(users.findById(residentUserId).orElseThrow().getUsername(),"Test-Only-2026");
        api(resident,"{}").andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
        var adminSession=login("test_admin","Admin-Test-Only-2026");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/fee-periods/"+periodId+"/start").session(adminSession))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
        api(adminSession,"{\"cutoff\":\"2026-01-10T00:00:00Z\"}").andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest());
        assertRolledBack();
    }
    @Test void postStartConfigLockedButExpectedEndRemainsEditable() {
        collection.start(admin,periodId);
        code("FEE_PERIOD_STARTED",()->periods.updateItem(admin,periodId,serviceFeeId,new BigDecimal("6000")));
        code("FEE_PERIOD_STARTED",()->periods.removeItem(admin,periodId,managementFeeId));
        code("FEE_PERIOD_STARTED",()->periods.addItem(admin,periodId,new com.bluemoon.modules.fee.dto.AddPeriodFeeItemRequest(serviceFeeId,new BigDecimal("6000"))));
        var end=timing.update(admin,periodId,new com.bluemoon.modules.fee.dto.UpdatePeriodTimingRequest("0",LocalDate.of(2027,2,1),"Extend expected end"));
        assertThat(end.expectedEndDate()).isEqualTo(LocalDate.of(2027,2,1));
        periods.close(admin,periodId);code("FEE_PERIOD_CLOSED",()->collection.start(admin,periodId));
        assertThat(count("payment_notifications")).isEqualTo(1);
    }
    @Test void invalidApartmentRollsBackWholeBatchAndCanRetry() {
        setup();jdbc.update("UPDATE apartments SET area=0.01 WHERE id=?",apartmentId);
        jdbc.update("UPDATE period_fee_items SET unit_price=0.01 WHERE fee_period_id=?",periodId);
        code("INVOICE_AMOUNT_INVALID",()->collection.start(admin,periodId));assertRolledBack();
        jdbc.update("UPDATE apartments SET area=80 WHERE id=?",apartmentId);
        assertThat(collection.start(admin,periodId).invoiceCount()).isEqualTo(2);
    }
    @Test void notificationDatabaseFailureRollsBackInvoicesStartAndEarlierNotifications() {
        setup();
        jdbc.execute("ALTER TABLE payment_notifications ADD CONSTRAINT ck_task05_notification_failure CHECK (recipient_user_id<>"+residentUserId+")");
        try {assertThatThrownBy(()->collection.start(admin,periodId)).isInstanceOf(org.springframework.dao.DataAccessException.class);assertRolledBack();}
        finally {jdbc.execute("ALTER TABLE payment_notifications DROP CHECK ck_task05_notification_failure");}
        var success=collection.start(admin,periodId);assertThat(success.invoiceCount()).isEqualTo(2);assertThat(count("payment_notifications")).isEqualTo(2);
    }
    @Autowired com.bluemoon.modules.vehicle.service.VehicleService vehicles;
    void monthlyParkingFixture() {
        tx(()->{
            jdbc.update("UPDATE fee_periods SET billing_version=2,year=2026,month=11 WHERE id=?",periodId);
            long fee=jdbc.queryForObject("SELECT id FROM fee_types WHERE code='PARKING_MOTORBIKE'",Long.class);
            periods.addItem(admin,periodId,new com.bluemoon.modules.fee.dto.AddPeriodFeeItemRequest(fee,new BigDecimal("70000")));
            long vehicle=Long.parseLong(vehicles.create(admin,new com.bluemoon.modules.vehicle.dto.VehicleRequest(Long.valueOf(fixtureHousehold.id()),"29ATEST01",com.bluemoon.modules.vehicle.entity.VehicleType.MOTORBIKE,LocalDate.parse("2026-11-01"))).id());
            vehicles.stop(admin,vehicle,LocalDate.parse("2026-11-02"));
            return null;
        });
    }
    @Test void monthlyParkingConcurrentStartsKeepOneInvoiceAndFrozenVehicleEvidence() throws Exception {
        monthlyParkingFixture();
        var pool=java.util.concurrent.Executors.newFixedThreadPool(3);
        var gate=new java.util.concurrent.CountDownLatch(1);
        try {
            var futures=new ArrayList<java.util.concurrent.Future<com.bluemoon.modules.fee.dto.StartFeePeriodResponse>>();
            for(int n=0;n<3;n++)futures.add(pool.submit(()->{gate.await();return collection.start(admin,periodId);}));
            gate.countDown();var first=futures.get(0).get(30,java.util.concurrent.TimeUnit.SECONDS);
            for(var f:futures)assertThat(f.get(30,java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(first);
            assertThat(first.totalAmount()).isEqualByComparingTo("1030000");
            assertThat(count("invoices")).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT JSON_LENGTH(ii.vehicles_snapshot) FROM invoice_items ii JOIN invoices i ON i.id=ii.invoice_id WHERE i.fee_period_id=? AND ii.calculation_method_snapshot='BY_VEHICLE'",Integer.class,periodId)).isEqualTo(1);
        } finally {gate.countDown();pool.shutdownNow();}
    }
    @Test void monthlyParkingFailureAfterIssuanceRollsBackAllFinancialAndStartWrites() {
        monthlyParkingFixture();
        jdbc.execute("ALTER TABLE payment_notifications ADD CONSTRAINT ck_monthly_failure CHECK (amount < 1)");
        try { assertThatThrownBy(()->collection.start(admin,periodId)).isInstanceOf(RuntimeException.class);assertRolledBack(); }
        finally { jdbc.execute("ALTER TABLE payment_notifications DROP CHECK ck_monthly_failure"); }
        var success=collection.start(admin,periodId);
        assertThat(success.totalAmount()).isEqualByComparingTo("1030000");
    }
    @Test void cannotStartCollectingAnUnfinishedServiceMonthAndRollsBackPricingLock() {
        tx(()->{jdbc.update("UPDATE fee_periods SET billing_version=2,year=2027,month=1,due_date='2027-02-20',expected_end_date='2027-02-28' WHERE id=?",periodId);return null;});
        code("SERVICE_MONTH_NOT_ENDED",()->collection.start(admin,periodId));assertRolledBack();
    }
    @Test void concurrentStartsByDifferentActorsProduceOneStableBatch() throws Exception {
        var staff=SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        var pool=java.util.concurrent.Executors.newFixedThreadPool(4);var gate=new java.util.concurrent.CountDownLatch(1);
        try {
            var futures=new ArrayList<java.util.concurrent.Future<com.bluemoon.modules.fee.dto.StartFeePeriodResponse>>();
            for(int n=0;n<4;n++){var actor=n%2==0?admin:staff;futures.add(pool.submit(()->{gate.await();return collection.start(actor,periodId);}));}
            gate.countDown();var first=futures.get(0).get(30,java.util.concurrent.TimeUnit.SECONDS);
            for(var future:futures)assertThat(future.get(30,java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(first);
            assertThat(count("invoices")).isEqualTo(1);assertThat(count("payment_notifications")).isEqualTo(1);
        } finally {gate.countDown();pool.shutdownNow();}
    }
    @Test void concurrentPriceEditAndStartUseSamePeriodLock() throws Exception {
        var staff=SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);var gate=new java.util.concurrent.CountDownLatch(1);
        try {
            var edit=pool.submit(()->{gate.await();try {periods.updateItem(staff,periodId,serviceFeeId,new BigDecimal("6000"));return true;}
                catch(BusinessException e){assertThat(e.code()).isEqualTo("FEE_PERIOD_STARTED");return false;}});
            var start=pool.submit(()->{gate.await();return collection.start(admin,periodId);});
            gate.countDown();var result=start.get(30,java.util.concurrent.TimeUnit.SECONDS);
            assertThat(result.totalAmount()).isEqualByComparingTo(edit.get(30,java.util.concurrent.TimeUnit.SECONDS)?"1040000":"960000");
            assertThat(jdbc.queryForObject("SELECT n.amount FROM payment_notifications n JOIN invoices i ON i.id=n.invoice_id WHERE i.fee_period_id=?",BigDecimal.class,periodId)).isEqualByComparingTo(result.totalAmount());
        } finally {gate.countDown();pool.shutdownNow();}
    }
    @Test void sameDayCutoffErrorIsNotSuppressedAndNotificationBoundaryIsMandatory() {
        var today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        jdbc.update("UPDATE households SET move_in_date=? WHERE apartment_id=?",today,apartmentId);
        jdbc.update("UPDATE residence_events SET effective_date=?,effective_at=NULL WHERE apartment_id=? AND event_type='MOVE_IN'",today,apartmentId);
        code("INVOICE_CUTOFF_TIME_AMBIGUOUS",()->collection.start(admin,periodId));assertRolledBack();
        assertThatThrownBy(()->notifications.record(null,null)).isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);
    }
}
