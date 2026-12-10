package com.bluemoon;
import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.service.*;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import jakarta.persistence.EntityManager;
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
class FeePeriodCompletionIntegrationTest {
    @Autowired FeePeriodService periods; @Autowired FeeTypeService fees; @Autowired FeePeriodTimingService timing;
    @Autowired FeePeriodPricingService pricing;
    @Autowired UserRepository users; @Autowired JdbcTemplate jdbc; @Autowired EntityManager em;
    SessionUser admin,staff;Long service,management;YearMonth month;
    @BeforeEach void setup() {
        admin=SessionUser.from(users.findByUsername("test_admin").orElseThrow());staff=SessionUser.from(users.findByUsername("test_staff").orElseThrow());month=YearMonth.now(FeePeriodDates.ZONE).plusMonths(1);
        service=Long.valueOf(fees.create(admin,new CreateFeeTypeRequest("SERVICE","Phí dịch vụ",null)).id());management=Long.valueOf(fees.create(staff,new CreateFeeTypeRequest("MANAGEMENT","Phí quản lý",null)).id());
    }
    Long create(int offset) { var m=month.plusMonths(offset);return Long.valueOf(periods.create(staff,FeePeriodTestRequests.create(m.getYear(),m.getMonthValue(),"Đợt kiểm tra "+offset,"Mô tả")).id()); }
    void addBoth(Long id) { periods.addItem(admin,id,new AddPeriodFeeItemRequest(service,new BigDecimal("7000.00")));periods.addItem(staff,id,new AddPeriodFeeItemRequest(management,new BigDecimal("5000.00"))); }
    @Test void validatesMetadataCreatesPendingAndSearchesNameOrCalendar() {
        var id=create(0);var detail=periods.detail(admin,id);assertThat(detail.period().name()).isEqualTo("Đợt kiểm tra 0");assertThat(detail.period().displayState()).isEqualTo("NOT_STARTED");assertThat(detail.period().pricingLockedAt()).isNull();
        assertThatThrownBy(()->periods.create(admin,FeePeriodTestRequests.create(month.getYear(),month.getMonthValue(),"Trùng",null))).hasMessageContaining("đợt");
        assertThatThrownBy(()->periods.updateMetadata(staff,id,new UpdateFeePeriodRequest(" ",null))).hasMessageContaining("bắt buộc");
        assertThatThrownBy(()->periods.updateMetadata(staff,id,new UpdateFeePeriodRequest("x".repeat(151),null))).hasMessageContaining("150");
        periods.updateMetadata(admin,id,new UpdateFeePeriodRequest("Tên riêng đã sửa","Mô tả mới"));
        assertThat(periods.list(staff,"riêng",null,null,"",0,20,"name,asc").totalElements()).isEqualTo(1);
        assertThat(periods.list(staff,detail.period().displayName(),null,null,"",0,20,"year,desc").totalElements()).isEqualTo(1);
        assertThatThrownBy(()->periods.close(staff,id)).hasMessageContaining("chưa bắt đầu");
    }
    @Test void removalPreservesCatalogAndReadditionUsesOneRowAndPositiveDecimal() {
        var id=create(0);assertThat(periods.detail(admin,id).period().serviceFeeState()).isEqualTo("NOT_CONFIGURED");addBoth(id);periods.removeItem(staff,id,service);
        var detail=periods.detail(admin,id);assertThat(detail.items()).hasSize(1);assertThat(detail.period().serviceFeeState()).isEqualTo("NOT_APPLICABLE");assertThat(detail.period().serviceUnitPrice()).isNull();
        assertThat(jdbc.queryForObject("select count(*) from fee_types where code in ('SERVICE','MANAGEMENT')",Integer.class)).isEqualTo(2);
        assertThatThrownBy(()->pricing.lockForIssuance(admin,id)).hasMessageContaining("cả");
        assertThatThrownBy(()->periods.addItem(admin,id,new AddPeriodFeeItemRequest(service,BigDecimal.ZERO))).hasMessageContaining("dương");
        periods.addItem(staff,id,new AddPeriodFeeItemRequest(service,new BigDecimal("1234.56")));assertThat(periods.detail(admin,id).period().serviceUnitPrice()).isEqualTo("1234.56");
        assertThat(periods.updateMetadata(admin,id,new UpdateFeePeriodRequest("Tên mới",null)).serviceUnitPrice()).isEqualTo("1234.56");
        assertThat(jdbc.queryForObject("select count(*) from period_fee_items where fee_period_id=?",Integer.class,id)).isEqualTo(2);
        assertThatThrownBy(()->periods.addItem(staff,id,new AddPeriodFeeItemRequest(service,BigDecimal.ONE))).hasMessageContaining("đã");
    }
    @Test void locksMetadataAndItemsButAllowsManagementEndThenOnlyReadAfterClose() {
        var id=create(0);addBoth(id);pricing.lockForIssuance(admin,id);
        assertThatThrownBy(()->periods.updateMetadata(staff,id,new UpdateFeePeriodRequest("Không được",null))).hasMessageContaining("khóa");assertThatThrownBy(()->periods.removeItem(staff,id,service)).hasMessageContaining("khóa");
        assertThatThrownBy(()->timing.update(staff,id,new UpdatePeriodTimingRequest("0",month.plusMonths(1).atDay(19),null))).hasMessageContaining("hạn thanh toán");
        timing.update(staff,id,new UpdatePeriodTimingRequest("0",month.plusMonths(1).atDay(25),"Điều chỉnh"));periods.close(staff,id);assertThat(periods.detail(admin,id).period().displayState()).isEqualTo("ENDED");
        assertThatThrownBy(()->timing.update(staff,id,new UpdatePeriodTimingRequest("1",month.plusMonths(1).atDay(28),null))).hasMessageContaining("đã");assertThat(timing.history(admin,id,0,10).totalElements()).isEqualTo(1);
    }
    @Test void mapsLegacyClosedWithoutInventingStartAndComputesGlobalStatistics() {
        var pending=create(0);var active=create(1);var ended=create(2);addBoth(active);pricing.lockForIssuance(admin,active);jdbc.update("update fee_periods set status='CLOSED',closed_at=UTC_TIMESTAMP(6) where id=?",ended);em.clear();
        assertThat(periods.detail(admin,ended).period().displayState()).isEqualTo("ENDED");assertThat(periods.detail(admin,ended).period().collectionStartedAt()).isNull();
        assertThat(periods.statistics(staff)).containsEntry("total",3L).containsEntry("notStarted",1L).containsEntry("collecting",1L).containsEntry("ended",1L);
        assertThat(periods.list(staff,"",null,null,"","NOT_STARTED",0,1,"year,desc").items().get(0).id()).isEqualTo(pending.toString());assertThat(periods.list(staff,"",null,null,"","COLLECTING",0,1,"year,desc").items().get(0).id()).isEqualTo(active.toString());
    }
    @Test void listingLoadsConfigurationInBulkWithoutPerRowQueries() {
        for(int i=0;i<12;i++) { var id=create(i);addBoth(id); }em.flush();em.clear();
        var stats=em.getEntityManagerFactory().unwrap(org.hibernate.SessionFactory.class).getStatistics();boolean previous=stats.isStatisticsEnabled();stats.setStatisticsEnabled(true);stats.clear();
        try { var page=periods.list(admin,"",null,null,"",0,20,"year,desc");assertThat(page.items()).hasSize(12);assertThat(page.items()).allSatisfy(p->{assertThat(p.managementUnitPrice()).isEqualTo("5000.00");assertThat(p.serviceUnitPrice()).isEqualTo("7000.00");});assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(5); } finally { stats.setStatisticsEnabled(previous); }
    }
}
