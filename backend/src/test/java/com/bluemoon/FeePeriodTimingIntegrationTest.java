package com.bluemoon;
import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.service.*;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest @ActiveProfiles({"dev","test"})
@ContextConfiguration(initializers=TestDatabaseGuard.class) @Transactional
class FeePeriodTimingIntegrationTest {
    @Autowired FeePeriodService periods;@Autowired FeePeriodTimingService timing;@Autowired FeePeriodBillingContextService issuance;@Autowired FeeTypeService fees;@Autowired UserRepository users;@Autowired JdbcTemplate jdbc;
    @Autowired jakarta.persistence.EntityManager em;
    SessionUser admin,staff;Long id,service,management;
    @BeforeEach void setup() {
        admin=SessionUser.from(users.findByUsername("test_admin").orElseThrow());staff=SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        id=Long.valueOf(periods.create(staff,FeePeriodTestRequests.create(2032,1)).id());
        jdbc.update("update fee_periods set billing_version=1,due_date='2032-01-20',expected_end_date='2032-01-31' where id=?",id);em.clear();
        service=Long.valueOf(fees.create(admin,new CreateFeeTypeRequest("SERVICE","Service",null)).id());management=Long.valueOf(fees.create(admin,new CreateFeeTypeRequest("MANAGEMENT","Management",null)).id());
        periods.addItem(staff,id,new AddPeriodFeeItemRequest(service,new BigDecimal("7000")));periods.addItem(staff,id,new AddPeriodFeeItemRequest(management,new BigDecimal("5000")));
    }
    @Test void independentDatesCanChangeBeforeStartAndAuditBothValuesWithoutPriceChanges() {
        var original=periods.detail(admin,id).items();
        var updated=timing.update(staff,id,new UpdatePeriodTimingRequest("0",LocalDate.of(2032,2,2),"Điều chỉnh",LocalDate.of(2032,1,25)));
        assertThat(updated.dueDate()).isEqualTo(LocalDate.of(2032,1,25));assertThat(updated.expectedEndDate()).isEqualTo(LocalDate.of(2032,2,2));
        var history=timing.history(admin,id,0,10).items().get(0);assertThat(history.previousDueDate()).isEqualTo(LocalDate.of(2032,1,20));assertThat(history.newDueDate()).isEqualTo(updated.dueDate());assertThat(history.changedBy()).isEqualTo(staff.id().toString());assertThat(history.changedAt()).isNotNull();
        assertThat(periods.detail(admin,id).items()).isEqualTo(original);
        var other=Long.valueOf(periods.create(admin,FeePeriodTestRequests.create(2032,2)).id());assertThat(timing.detail(admin,other).dueDate()).isEqualTo(LocalDate.of(2032,3,20));
    }
    @Test void activeCanExtendEndButCannotChangeDeadlineThenClosedIsReadOnly() {
        var context=issuance.forIssuance(admin,id);var start=context.timing().actualStartedAt();assertThat(start).isNotNull();
        assertThat(issuance.forIssuance(staff,id).timing().actualStartedAt()).isEqualTo(start);
        assertThatThrownBy(()->timing.update(staff,id,new UpdatePeriodTimingRequest("0",LocalDate.of(2032,2,2),null,LocalDate.of(2032,1,21)))).hasMessageContaining("hạn thanh toán");
        var updated=timing.update(staff,id,new UpdatePeriodTimingRequest("0",LocalDate.of(2032,2,2),"Gia hạn mốc quản lý"));assertThat(updated.actualStartedAt()).isEqualTo(start);
        periods.close(admin,id);var closed=timing.detail(admin,id);assertThat(closed.actualEndedAt()).isNotNull();assertThat(closed.canEdit()).isFalse();
        assertThatThrownBy(()->timing.update(staff,id,new UpdatePeriodTimingRequest("1",LocalDate.of(2032,2,3),null))).hasMessageContaining("kết thúc");assertThat(timing.history(admin,id,0,10).totalElements()).isEqualTo(1);
    }
    @Test void validatesRequiredIndependentDatesAndStaleRevision() {
        assertThatThrownBy(()->periods.create(admin,new CreateFeePeriodRequest(2033,1,"Missing",null,null,null))).hasMessageContaining("Hạn thanh toán");
        assertThatThrownBy(()->timing.update(staff,id,new UpdatePeriodTimingRequest("0",LocalDate.of(2032,1,19),null))).hasMessageContaining("hạn thanh toán");
        timing.update(staff,id,new UpdatePeriodTimingRequest("0",LocalDate.of(2032,2,1),null));
        assertThatThrownBy(()->timing.update(staff,id,new UpdatePeriodTimingRequest("0",LocalDate.of(2032,2,3),null))).hasMessageContaining("thay đổi");
        assertThat(timing.update(staff,id,new UpdatePeriodTimingRequest("1",LocalDate.of(2032,2,1),null)).revision()).isEqualTo("1");assertThat(timing.history(admin,id,0,10).totalElements()).isEqualTo(1);
    }
    @Test void legacyPendingMissingDatesCanBeExplicitlyConfiguredWithoutCalendarSettings() {
        jdbc.update("update fee_periods set due_date=null,expected_end_date=null where id=?",id);
        var response=timing.update(staff,id,new UpdatePeriodTimingRequest("0",LocalDate.of(2032,2,29),null,LocalDate.of(2032,2,28)));
        assertThat(response.dueDate()).isEqualTo(LocalDate.of(2032,2,28));assertThat(response.expectedEndDate()).isEqualTo(LocalDate.of(2032,2,29));
    }
}
