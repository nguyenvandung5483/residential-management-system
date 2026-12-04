package com.bluemoon;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.fee.entity.FeeType;
import com.bluemoon.modules.household.dto.*;
import com.bluemoon.modules.household.service.HouseholdService;
import com.bluemoon.modules.invoice.dto.InvoiceCalculationDraft;
import com.bluemoon.modules.invoice.service.InvoiceCalculationService;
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
@Transactional
class InvoiceCalculationIntegrationTest {
    private static final AtomicLong IDS=new AtomicLong(890000000000L);
    private static final ZoneId ZONE=ZoneId.of("Asia/Ho_Chi_Minh");
    @Autowired InvoiceCalculationService calculator;
    @Autowired HouseholdService households;
    @Autowired ApartmentRepository apartments;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    SessionUser admin; Long apartmentId; Long periodId; Long residentUserId;
    @BeforeEach void setup(){
        admin=SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        var a=new Apartment();a.update("CALC-"+IDS.incrementAndGet(),1,new BigDecimal("80.00"));apartmentId=apartments.saveAndFlush(a).getId();
        periodId=IDS.incrementAndGet();
        jdbc.update("INSERT INTO fee_types(id,code,name,calculation_method,active,created_at,updated_at) VALUES(?, 'SERVICE','Phí dịch vụ','BY_AREA',true,NOW(6),NOW(6)),(?, 'MANAGEMENT','Phí quản lý','BY_AREA',true,NOW(6),NOW(6))",periodId+1,periodId+2);
        jdbc.update("INSERT INTO fee_periods(id,year,month,name,created_by,due_date,expected_end_date) VALUES(?,2026,1,'Calculation fixture',?,'2026-01-20','2026-01-31')",periodId,admin.id());
        var h=households.create(admin,new CreateHouseholdRequest(apartmentId,LocalDate.of(2026,1,1),null,
                new CreateHouseholdRequest.RepresentativeInput("Snapshot head",LocalDate.of(1980,1,1),Gender.MALE,null,Long.toString(IDS.incrementAndGet()),null),
                new CreateHouseholdRequest.AccountInput("calc_"+IDS.incrementAndGet(),"Test-Only-2026",null),List.of()));
        jdbc.update("INSERT INTO period_fee_items(fee_period_id,fee_type_id,unit,unit_price,applicable,created_at) VALUES(?,?, 'VND/M2/MONTH',5000.00,true,NOW(6)),(?,?, 'VND/M2/MONTH',7000.00,true,NOW(6))",periodId,periodId+1,periodId,periodId+2);
        residentUserId=Long.valueOf(h.account().id());
        em.clear();
    }
    Instant cutoff(){return LocalDate.of(2026,1,10).atTime(12,0).atZone(ZONE).toInstant();}
    void code(String expected,Runnable action){assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,e->assertThat(e.code()).isEqualTo(expected));}
    @Test void calculatesEightySquareMetersWithTwoAreaFeesAndSumsRoundedLines(){
        InvoiceCalculationDraft d=calculator.calculate(admin,periodId,apartmentId,cutoff());
        assertThat(d.apartmentCodeSnapshot()).startsWith("CALC-");assertThat(d.apartmentAreaSnapshot()).isEqualByComparingTo("80.00");
        assertThat(d.items()).extracting(x->x.amount()).containsExactlyInAnyOrder(new BigDecimal("400000"),new BigDecimal("560000"));
        assertThat(d.totalAmount()).isEqualByComparingTo("960000");assertThat(d.totalAmount()).isEqualByComparingTo(d.items().stream().map(x->x.amount()).reduce(BigDecimal.ZERO,BigDecimal::add));
        assertThat(d.items()).allSatisfy(x->{assertThat(x.unitSnapshot()).isEqualTo("VND/M2/MONTH");assertThat(x.areaSnapshot()).isEqualByComparingTo("80.00");});
    }
    @Test void roundsEachLineHalfUpBeforeSumming(){
        jdbc.update("UPDATE apartments SET area=1.00 WHERE id=?",apartmentId);jdbc.update("UPDATE period_fee_items SET unit_price=1.49 WHERE fee_period_id=? AND fee_type_id=?",periodId,periodId+1);
        jdbc.update("UPDATE period_fee_items SET unit_price=1.50 WHERE fee_period_id=? AND fee_type_id=?",periodId,periodId+2);em.clear();
        var d=calculator.calculate(admin,periodId,apartmentId,cutoff());assertThat(d.items()).extracting(x->x.amount()).containsExactlyInAnyOrder(new BigDecimal("1"),new BigDecimal("2"));assertThat(d.totalAmount()).isEqualByComparingTo("3");
        jdbc.update("UPDATE period_fee_items SET unit_price=1.51 WHERE fee_period_id=? AND fee_type_id=?",periodId,periodId+1);em.clear();
        assertThat(calculator.calculate(admin,periodId,apartmentId,cutoff()).totalAmount()).isEqualByComparingTo("4");
    }
    @Test void decimalAreaAndPriceUseExactTwoDecimalsBeforeHalfUp(){
        jdbc.update("UPDATE apartments SET area=80.25 WHERE id=?",apartmentId);jdbc.update("UPDATE period_fee_items SET unit_price=5000.25 WHERE fee_period_id=? AND fee_type_id=?",periodId,periodId+1);em.clear();
        var d=calculator.calculate(admin,periodId,apartmentId,cutoff());assertThat(d.items().stream().map(x->x.amount()).reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo("963020");assertThat(d.totalAmount()).isEqualByComparingTo("963020");
    }
    @Test void draftSnapshotsSurviveSourceChangesAndNothingIsPersisted(){
        var d=calculator.calculate(admin,periodId,apartmentId,cutoff());long invoices=jdbc.queryForObject("SELECT COUNT(*) FROM invoices",Long.class),items=jdbc.queryForObject("SELECT COUNT(*) FROM invoice_items",Long.class);
        jdbc.update("UPDATE apartments SET code='CHANGED',area=99 WHERE id=?",apartmentId);jdbc.update("UPDATE fee_types SET name='Renamed',active=false WHERE id=?",periodId+1);em.clear();
        assertThat(d.apartmentCodeSnapshot()).startsWith("CALC-");assertThat(d.apartmentAreaSnapshot()).isEqualByComparingTo("80");assertThat(d.items().stream().filter(x->x.feeTypeId().equals(periodId+1)).findFirst().orElseThrow().feeNameSnapshot()).isEqualTo("Phí dịch vụ");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM invoices",Long.class)).isEqualTo(invoices);assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM invoice_items",Long.class)).isEqualTo(items);
        code("INVOICE_FEE_TYPE_INVALID",()->calculator.calculate(admin,periodId,apartmentId,cutoff()));
    }
    @Test void rejectsEmptyPricingAndAmountsThatRoundToZero(){
        jdbc.update("UPDATE period_fee_items SET applicable=false WHERE fee_period_id=?",periodId);em.clear();code("INVOICE_PRICING_EMPTY",()->calculator.calculate(admin,periodId,apartmentId,cutoff()));
        jdbc.update("UPDATE period_fee_items SET unit_price=0.01,applicable=true WHERE fee_period_id=? AND fee_type_id=?",periodId,periodId+1);jdbc.update("UPDATE apartments SET area=0.01 WHERE id=?",apartmentId);em.clear();code("INVOICE_AMOUNT_INVALID",()->calculator.calculate(admin,periodId,apartmentId,cutoff()));
    }
    @Test void residentCannotCalculateAndVacantApartmentHasNoDraft(){

        // Staff is management and is allowed; a resident session is explicitly rejected.
        var residentAccount=users.findById(residentUserId).orElseThrow();
        code("FORBIDDEN",()->calculator.calculate(new SessionUser(residentAccount.getId(),residentAccount.getUsername(),residentAccount.getFullName(),com.bluemoon.modules.user.entity.Role.RESIDENT,residentAccount.getAuthVersion()),periodId,apartmentId,cutoff()));
        jdbc.update("UPDATE households SET move_out_date='2026-01-05' WHERE apartment_id=?",apartmentId);em.clear();code("INVOICE_APARTMENT_VACANT",()->calculator.calculate(admin,periodId,apartmentId,cutoff()));
    }
}
