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

@SpringBootTest
@ActiveProfiles({"dev","test"})
@ContextConfiguration(initializers=TestDatabaseGuard.class)
class InvoiceIssuanceIntegrationTest {
    private static final AtomicLong IDS=new AtomicLong(910000000000L);
    private final List<Long> fixtureApartments=new ArrayList<>(), fixturePeriods=new ArrayList<>(), fixtureUsers=new ArrayList<>(), fixtureFees=new ArrayList<>();
    @Autowired com.bluemoon.modules.invoice.service.InvoiceIssuanceService issuance;
    @Autowired org.springframework.transaction.PlatformTransactionManager manager;
    <T> T tx(java.util.function.Supplier<T> action) {
        return new org.springframework.transaction.support.TransactionTemplate(manager).execute(status -> action.get());
    }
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
                jdbc.update("DELETE FROM invoice_items WHERE invoice_id IN (SELECT id FROM invoices WHERE fee_period_id=?)",id);
                jdbc.update("DELETE FROM invoices WHERE fee_period_id=?",id);
                jdbc.update("DELETE FROM period_fee_items WHERE fee_period_id=?",id);
                jdbc.update("DELETE FROM fee_periods WHERE id=?",id);
            }
            for(Long id:fixtureApartments) {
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
    @Test @Transactional void singlePersistsSnapshotsAndRetryKeepsHistoricalResponsibility() {
        started();
        var invoice=tx(()->issuance.issueApartment(admin,periodId,apartmentId).orElseThrow());
        assertThat(invoice.getTotalAmount()).isEqualByComparingTo("960000");
        assertThat(invoice.getStatus().name()).isEqualTo("UNPAID");
        assertThat(invoice.getIssuedBy().getId()).isEqualTo(admin.id());
        assertThat(count("invoice_items")).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT SUM(amount) FROM invoice_items WHERE invoice_id=?",BigDecimal.class,invoice.getId())).isEqualByComparingTo(invoice.getTotalAmount());
        var originalItems=jdbc.queryForList("SELECT fee_name_snapshot,unit_snapshot,area_snapshot,unit_price_snapshot,amount FROM invoice_items WHERE invoice_id=? ORDER BY id",invoice.getId());
        jdbc.update("UPDATE apartments SET area=99,code=CONCAT(code,'X') WHERE id=?",apartmentId);
        jdbc.update("UPDATE fee_types SET name='Changed name' WHERE id=?",serviceFeeId);
        jdbc.update("UPDATE period_fee_items SET unit_price=9999 WHERE fee_period_id=?",periodId);
        households.changeRepresentative(admin,Long.valueOf(fixtureHousehold.id()),new ChangeRepresentativeRequest(
                Long.valueOf(fixtureHousehold.members().get(1).id()),new CreateHouseholdRequest.AccountInput("next_"+IDS.incrementAndGet(),"Test-Only-2026",null),
                false,"Member",LocalDate.of(2026,1,12),"Change after cutoff"));
        var afterChange=issuance.issueApartment(admin,periodId,apartmentId).orElseThrow();
        assertThat(afterChange.getResponsibleUser().getId()).isEqualTo(residentUserId);
        households.moveOut(admin,Long.valueOf(fixtureHousehold.id()),new MoveOutHouseholdRequest(LocalDate.of(2026,1,15),"Departure"));
        households.create(admin,new CreateHouseholdRequest(apartmentId,LocalDate.of(2026,1,20),null,
                new CreateHouseholdRequest.RepresentativeInput("New household",LocalDate.of(1980,1,1),Gender.MALE,null,Long.toString(IDS.incrementAndGet()),null),
                new CreateHouseholdRequest.AccountInput("new_"+IDS.incrementAndGet(),"Test-Only-2026",null),List.of()));
        jdbc.update("UPDATE residents SET full_name='New name' WHERE household_id=?",invoice.getHousehold().getId());
        em.flush();em.clear();
        var retry=tx(()->issuance.issueApartment(admin,periodId,apartmentId).orElseThrow());
        assertThat(retry.getId()).isEqualTo(invoice.getId());
        assertThat(jdbc.queryForList("SELECT fee_name_snapshot,unit_snapshot,area_snapshot,unit_price_snapshot,amount FROM invoice_items WHERE invoice_id=? ORDER BY id",invoice.getId())).isEqualTo(originalItems);
        assertThat(retry.getTotalAmount()).isEqualByComparingTo("960000");
        assertThat(retry.getResponsibleUser().getId()).isEqualTo(residentUserId);
        assertThat(retry.getHousehold().getId()).isEqualTo(invoice.getHousehold().getId());
        assertThat(retry.getApartmentAreaSnapshot()).isEqualByComparingTo("80");
        assertThat(retry.getPayerNameSnapshot()).isEqualTo("Snapshot head");
        assertThat(retry.getIssuedAt()).isEqualTo(invoice.getIssuedAt());
        assertThat(count("invoices")).isEqualTo(1);
    }
    @Test void firstSingleIssuanceStartsAndLocksPeriodInSameTransaction() {
        var invoice=tx(()->issuance.issueApartment(admin,periodId,apartmentId).orElseThrow());
        assertThat(invoice.getTotalAmount()).isEqualByComparingTo("960000");
        assertThat(jdbc.queryForObject("SELECT collection_started_at FROM fee_periods WHERE id=?",java.sql.Timestamp.class,periodId)).isNotNull();
        assertThat(jdbc.queryForObject("SELECT pricing_locked_at FROM fee_periods WHERE id=?",java.sql.Timestamp.class,periodId)).isNotNull();
    }
    @Test void skipsVacantAtFixedCutoffIncludingHouseholdsArrivingLater() {
        started();jdbc.update("UPDATE households SET move_out_date='2026-01-05' WHERE apartment_id=?",apartmentId);
        assertThat(tx(()->issuance.issueApartment(admin,periodId,apartmentId))).isEmpty();
        jdbc.update("UPDATE households SET move_in_date='2026-02-01',move_out_date=NULL WHERE apartment_id=?",apartmentId);
        assertThat(tx(()->issuance.issueApartment(admin,periodId,apartmentId))).isEmpty();
        assertThat(count("invoices")).isZero();
    }
    @Test void rejectsMissingMandatoryFeeAndClosedAndCallsWithoutTransaction() {
        assertThatThrownBy(()->issuance.issueApartment(admin,periodId,apartmentId)).isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);
        assertThatThrownBy(()->issuance.issuePeriod(admin,periodId)).isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);
        jdbc.update("UPDATE period_fee_items SET applicable=false WHERE fee_period_id=? AND fee_type_id=?",periodId,managementFeeId);
        code("FEE_PERIOD_PRICING_INCOMPLETE",()->tx(()->issuance.issuePeriod(admin,periodId)));
        assertThat(jdbc.queryForObject("SELECT pricing_locked_at FROM fee_periods WHERE id=?",java.sql.Timestamp.class,periodId)).isNull();
        jdbc.update("UPDATE fee_periods SET status='CLOSED',closed_at=NOW(6) WHERE id=?",periodId);
        assertThatThrownBy(()->tx(()->issuance.issueApartment(admin,periodId,apartmentId))).isInstanceOf(BusinessException.class);
        assertThat(count("invoices")).isZero();
    }
    @Test void bulkIsAtomicAndRollsBackStartAndPricingThenRetries() {
        setup(); // Guarantees an earlier occupied apartment in this test.
        // Highest ID fixture fails after prior occupied apartments have already been saved.
        jdbc.update("UPDATE apartments SET area=0.01 WHERE id=?",apartmentId);
        jdbc.update("UPDATE period_fee_items SET unit_price=0.01 WHERE fee_period_id=?",periodId);
        code("INVOICE_AMOUNT_INVALID",()->tx(()->issuance.issuePeriod(admin,periodId)));
        assertThat(count("invoices")).isZero();assertThat(count("invoice_items")).isZero();
        assertThat(jdbc.queryForObject("SELECT collection_started_at FROM fee_periods WHERE id=?",java.sql.Timestamp.class,periodId)).isNull();
        assertThat(jdbc.queryForObject("SELECT pricing_locked_at FROM fee_periods WHERE id=?",java.sql.Timestamp.class,periodId)).isNull();
        jdbc.update("UPDATE apartments SET area=80 WHERE id=?",apartmentId);
        jdbc.update("UPDATE period_fee_items SET unit_price=CASE WHEN fee_type_id=? THEN 5000 ELSE 7000 END WHERE fee_period_id=?",serviceFeeId,periodId);
        var result=tx(()->issuance.issuePeriod(admin,periodId));
        assertThat(result).extracting(x->x.getApartment().getId()).contains(apartmentId);
        assertThat(result).allSatisfy(x->assertThat(x.getTotalAmount()).isEqualByComparingTo("960000"));
        var started=jdbc.queryForObject("SELECT collection_started_at FROM fee_periods WHERE id=?",java.sql.Timestamp.class,periodId);
        assertThat(tx(()->issuance.issuePeriod(admin,periodId))).extracting(x->x.getId()).containsExactlyElementsOf(result.stream().map(x->x.getId()).toList());
        assertThat(jdbc.queryForObject("SELECT collection_started_at FROM fee_periods WHERE id=?",java.sql.Timestamp.class,periodId)).isEqualTo(started);
    }
    @Test void issuanceUsesCurrentCompletePricingDespiteOlderRepeatableReadSnapshot() {
        started();
        jdbc.update("UPDATE period_fee_items SET applicable=false WHERE fee_period_id=? AND fee_type_id=?",periodId,managementFeeId);
        var invoice=tx(()->{
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM period_fee_items WHERE fee_period_id=? AND applicable=true",Long.class,periodId)).isEqualTo(1);
            var other=new org.springframework.transaction.support.TransactionTemplate(manager);
            other.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            other.executeWithoutResult(status->jdbc.update("UPDATE period_fee_items SET applicable=true WHERE fee_period_id=? AND fee_type_id=?",periodId,managementFeeId));
            return issuance.issueApartment(admin,periodId,apartmentId).orElseThrow();
        });
        assertThat(invoice.getTotalAmount()).isEqualByComparingTo("960000");
        assertThat(count("invoice_items")).isEqualTo(2);
    }
    @Test void ambiguousCutoffIsPropagatedWithoutSaving() {
        started();jdbc.update("UPDATE households SET move_in_date='2026-01-10' WHERE apartment_id=?",apartmentId);
        jdbc.update("UPDATE residence_events SET effective_date='2026-01-10',effective_at=NULL WHERE apartment_id=? AND event_type='MOVE_IN'",apartmentId);
        code("INVOICE_CUTOFF_TIME_AMBIGUOUS",()->tx(()->issuance.issueApartment(admin,periodId,apartmentId)));
        assertThat(count("invoices")).isZero();assertThat(count("invoice_items")).isZero();
    }
    @Test void retryCannotIssueIntoClosedPeriodEvenWhenInvoiceAlreadyExists() {
        started();
        var original=tx(()->issuance.issueApartment(admin,periodId,apartmentId).orElseThrow());
        var before=jdbc.queryForMap("SELECT * FROM invoices WHERE id=?",original.getId());
        jdbc.update("UPDATE fee_periods SET status='CLOSED',closed_at=NOW(6) WHERE id=?",periodId);
        assertThatThrownBy(()->tx(()->issuance.issueApartment(admin,periodId,apartmentId))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(()->tx(()->issuance.issuePeriod(admin,periodId))).isInstanceOf(BusinessException.class);
        assertThat(jdbc.queryForMap("SELECT * FROM invoices WHERE id=?",original.getId())).isEqualTo(before);
        assertThat(count("invoice_items")).isEqualTo(2);
    }
    @Test void eitherMandatoryFeeMissingPreventsSingleIssuanceBeforeAnyWrite() {
        for(Long missingFee:List.of(serviceFeeId,managementFeeId)) {
            jdbc.update("UPDATE period_fee_items SET applicable=(fee_type_id<>?) WHERE fee_period_id=?",missingFee,periodId);
            code("FEE_PERIOD_PRICING_INCOMPLETE",()->tx(()->issuance.issueApartment(admin,periodId,apartmentId)));
            assertThat(count("invoices")).isZero();assertThat(count("invoice_items")).isZero();
            var timestamps=jdbc.queryForMap("SELECT pricing_locked_at,collection_started_at FROM fee_periods WHERE id=?",periodId);
            assertThat(timestamps.values()).containsOnlyNulls();
        }
    }
    @Test void concurrentSingleAndBulkRequestsReturnOneInvoicePerApartment() throws Exception {
        started();
        var staff=SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        var pool=java.util.concurrent.Executors.newFixedThreadPool(4);
        var gate=new java.util.concurrent.CountDownLatch(1);
        try {
            var futures=new ArrayList<java.util.concurrent.Future<Long>>();
            for(int n=0;n<4;n++) { final boolean bulk=n%2==0;
                futures.add(pool.submit(()->{gate.await();return tx(()->{
                    // Establish an older REPEATABLE READ snapshot before waiting on issuance locks.
                    jdbc.queryForObject("SELECT COUNT(*) FROM invoices",Long.class);
                    return bulk?issuance.issuePeriod(staff,periodId).stream().filter(x->x.getApartment().getId().equals(apartmentId)).findFirst().orElseThrow().getId():issuance.issueApartment(admin,periodId,apartmentId).orElseThrow().getId();
                });}));
            }
            gate.countDown();var ids=new HashSet<Long>();
            for(var future:futures)ids.add(future.get(30,java.util.concurrent.TimeUnit.SECONDS));
            assertThat(ids).hasSize(1);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM invoices WHERE fee_period_id=? AND apartment_id=?",Long.class,periodId,apartmentId)).isEqualTo(1);
        } finally {pool.shutdownNow();}
    }
}
