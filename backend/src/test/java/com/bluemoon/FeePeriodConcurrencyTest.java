package com.bluemoon;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.repository.*;
import com.bluemoon.modules.fee.service.*;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class FeePeriodConcurrencyTest {
    @Autowired FeePeriodService periods;
    @Autowired FeePeriodPricingService pricing;
    @Autowired FeeTypeService fees;
    @Autowired FeePeriodRepository periodRows;
    @Autowired PeriodFeeItemRepository itemRows;
    @Autowired FeeTypeRepository feeRows;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;
    TransactionTemplate tx;
    SessionUser admin, staff;
    Long serviceId, managementId;
    final Set<Long> createdPeriods = ConcurrentHashMap.newKeySet();

    @BeforeEach void setup() {
        assertThat(jdbc.queryForObject("select count(*) from fee_types where code in ('SERVICE','MANAGEMENT')", Integer.class)).isZero();
        tx = new TransactionTemplate(transactions);
        admin = SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        staff = SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        String prefix = "PeriodRace_" + UUID.randomUUID();
        serviceId = Long.valueOf(fees.create(admin, new CreateFeeTypeRequest("SERVICE", prefix + "S", null)).id());
        managementId = Long.valueOf(fees.create(staff, new CreateFeeTypeRequest("MANAGEMENT", prefix + "M", null)).id());
    }
    @AfterEach void cleanup() {
        for (Long id : createdPeriods) { jdbc.update("delete from period_fee_items where fee_period_id=?", id); jdbc.update("delete from fee_periods where id=?", id); }
        for (Long id : Arrays.asList(serviceId, managementId)) if (id != null) jdbc.update("delete from fee_types where id=?", id);
    }
    Long create(SessionUser actor, int month) {
        Long id = Long.valueOf(periods.create(actor, FeePeriodTestRequests.create(9998, month)).id()); createdPeriods.add(id); return id;
    }
    void add(Long id) { periods.addItem(admin, id, new AddPeriodFeeItemRequest(serviceId, new BigDecimal("10.00"))); }
    void addManagement(Long id) { periods.addItem(staff,id,new AddPeriodFeeItemRequest(managementId,new BigDecimal("5.00"))); }
    String storedPrice(Long id) { return jdbc.queryForObject("select unit_price from period_fee_items where fee_period_id=? and fee_type_id=?", BigDecimal.class, id, serviceId).toPlainString(); }
    java.sql.Timestamp lockedAt(Long id) { return jdbc.queryForObject("select pricing_locked_at from fee_periods where id=?", java.sql.Timestamp.class, id); }
    List<Integer> race(Callable<Integer> first, Callable<Integer> second) throws Exception {
        var pool = Executors.newFixedThreadPool(2); var ready = new CountDownLatch(2); var start = new CountDownLatch(1);
        try {
            var a = pool.submit(() -> { ready.countDown(); start.await(); return perform(first); });
            var b = pool.submit(() -> { ready.countDown(); start.await(); return perform(second); });
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue(); start.countDown();
            return List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
        } finally { start.countDown(); pool.shutdownNow(); pool.awaitTermination(10, TimeUnit.SECONDS); }
    }
    int perform(Callable<Integer> action) throws Exception {
        try { return action.call(); }
        catch (BusinessException error) { return error.status().value(); }
        catch (DataIntegrityViolationException error) { return 409; }
    }
    <T> T otherThread(Callable<T> action) {
        var pool = Executors.newSingleThreadExecutor();
        try { return pool.submit(action).get(20, TimeUnit.SECONDS); }
        catch (Exception error) { throw new IllegalStateException(error); }
        finally { pool.shutdownNow(); }
    }

    @Test void simultaneousSameCalendarPeriodCreatesOnlyOne() throws Exception {
        assertThat(race(() -> { create(admin, 12); return 201; }, () -> { create(staff, 12); return 201; })).containsExactlyInAnyOrder(201, 409);
        assertThat(jdbc.queryForObject("select count(*) from fee_periods where year=9998 and month=12", Integer.class)).isEqualTo(1);
    }
    @Test void simultaneousSameFeeCreatesOnlyOnePrice() throws Exception {
        Long id = create(admin, 1);
        assertThat(race(() -> { add(id); return 201; }, () -> { periods.addItem(staff, id, new AddPeriodFeeItemRequest(serviceId, new BigDecimal("20.00"))); return 201; }))
                .containsExactlyInAnyOrder(201, 409);
        assertThat(jdbc.queryForObject("select count(*) from period_fee_items where fee_period_id=?", Integer.class, id)).isEqualTo(1);
    }
    @Test void differentFeePricesCanBeConfiguredConcurrentlyWithoutLostRows() throws Exception {
        Long id = create(admin, 2);
        assertThat(race(() -> { add(id); return 201; }, () -> { periods.addItem(staff, id, new AddPeriodFeeItemRequest(managementId, new BigDecimal("20.00"))); return 201; }))
                .containsExactly(201, 201);
        assertThat(periods.detail(admin, id).items()).hasSize(2);
    }
    @Test void pendingCloseIsRejectedWhileEditingRemainsAllowed() throws Exception {
        Long id=create(admin,3);add(id);
        assertThat(race(()->{periods.close(admin,id);return 200;},()->{periods.updateItem(staff,id,serviceId,new BigDecimal("20.00"));return 200;})).containsExactly(409,200);
        assertThat(storedPrice(id)).isEqualTo("20.00");assertThat(periods.detail(admin,id).period().status().name()).isEqualTo("OPEN");
    }
    @Test void freezeAndEditReturnTheSameFinalPriceForFutureInvoiceSnapshots() throws Exception {
        Long id = create(admin, 4); add(id); addManagement(id);
        var frozen = new java.util.concurrent.atomic.AtomicReference<FeePeriodDetailResponse>();
        var result = race(() -> { frozen.set(tx.execute(s -> pricing.lockForIssuance(admin, id))); return 200; },
                () -> { periods.updateItem(staff, id, serviceId, new BigDecimal("20.00")); return 200; });
        assertThat(result.get(0)).isEqualTo(200); assertThat(result.get(1)).isIn(200, 409);
        assertThat(lockedAt(id)).isNotNull();
        assertThat(frozen.get().items().get(0).unitPrice()).isEqualTo(storedPrice(id));
        assertThat(storedPrice(id)).isEqualTo(result.get(1) == 200 ? "20.00" : "10.00");
    }
    @Test void closeAndFreezeHaveAValidSerialOutcome() throws Exception {
        Long id = create(admin, 5); add(id); addManagement(id);
        var result = race(() -> { tx.execute(s -> pricing.lockForIssuance(admin, id)); return 200; }, () -> { periods.close(staff, id); return 200; });
        assertThat(result.get(0)).isEqualTo(200);assertThat(result.get(1)).isIn(200,409);
        assertThat(periods.detail(admin,id).period().status().name()).isEqualTo(result.get(1)==200?"CLOSED":"OPEN");
        assertThat(lockedAt(id)).isNotNull();
        assertThat(storedPrice(id)).isEqualTo("10.00");
    }
    @Test void feeDeactivationAndNewConfigurationSerializeWithoutLosingHistory() throws Exception {
        Long id = create(admin, 6);
        var result = race(() -> { add(id); return 201; }, () -> { fees.changeStatus(staff, serviceId, false); return 200; });
        assertThat(result.get(0)).isIn(201, 409); assertThat(result.get(1)).isEqualTo(200);
        assertThat(fees.detail(admin, serviceId).active()).isFalse();
        assertThat(periods.detail(admin, id).items()).hasSize(result.get(0) == 201 ? 1 : 0);
    }
    @Test void issuanceGuardRequiresAnExistingTransactionAndRollsBackLockOnFailure() {
        Long id = create(admin, 7); add(id); addManagement(id);
        assertThatThrownBy(() -> pricing.lockForIssuance(admin, id)).isInstanceOf(IllegalTransactionStateException.class);
        assertThat(lockedAt(id)).isNull();
        assertThatThrownBy(() -> tx.execute(s -> { pricing.lockForIssuance(admin, id); throw new IllegalStateException("Simulated issuing failure"); }))
                .hasMessage("Simulated issuing failure");
        assertThat(lockedAt(id)).isNull();
        periods.updateItem(staff, id, serviceId, new BigDecimal("25.00"));
        var first = tx.execute(s -> pricing.lockForIssuance(admin, id));
        var again = tx.execute(s -> pricing.lockForIssuance(staff, id));
        assertThat(again.period().pricingLockedAt()).isEqualTo(first.period().pricingLockedAt());
        assertThat(again.items().get(0).unitPrice()).isEqualTo("25.00");
    }
    @Test void staleRepeatableReadSnapshotCannotFreezeAnOutdatedPrice() {
        Long id = create(admin, 8); add(id); addManagement(id);
        var frozen = tx.execute(s -> {
            periodRows.findById(id).orElseThrow(); itemRows.findItems(id); feeRows.findById(serviceId).orElseThrow();
            otherThread(() -> periods.updateItem(staff, id, serviceId, new BigDecimal("35.00")));
            return pricing.lockForIssuance(admin, id);
        });
        assertThat(frozen.items().get(0).unitPrice()).isEqualTo("35.00");
        assertThat(storedPrice(id)).isEqualTo("35.00");
    }
    @Test void cachedPeriodCannotBypassACommittedPricingLock() {
        Long id = create(admin, 9); add(id); addManagement(id);
        assertThatThrownBy(() -> tx.execute(s -> {
            periodRows.findById(id).orElseThrow(); itemRows.findItems(id);
            otherThread(() -> tx.execute(other -> pricing.lockForIssuance(staff, id)));
            return periods.updateItem(admin, id, serviceId, new BigDecimal("99.00"));
        })).hasMessage("Đơn giá đợt thu phí đã bị khóa");
        assertThat(storedPrice(id)).isEqualTo("10.00");
    }
    @Test void cachedFeeCannotBypassACommittedDeactivation() {
        Long id = create(admin, 10);
        assertThatThrownBy(() -> tx.execute(s -> {
            feeRows.findById(serviceId).orElseThrow(); periodRows.findById(id).orElseThrow();
            otherThread(() -> fees.changeStatus(staff, serviceId, false));
            return periods.addItem(admin, id, new AddPeriodFeeItemRequest(serviceId, new BigDecimal("1.00")));
        })).hasMessageContaining("Loại phí đã ngừng sử dụng");
        assertThat(periods.detail(admin, id).items()).isEmpty();
    }
    @Test void cachedItemCannotTurnAnExplicitEditIntoAnIncorrectNoOp() {
        Long id = create(admin, 11); add(id);
        tx.execute(s -> {
            itemRows.findItems(id);
            otherThread(() -> periods.updateItem(staff, id, serviceId, new BigDecimal("20.00")));
            return periods.updateItem(admin, id, serviceId, new BigDecimal("10.00"));
        });
        assertThat(storedPrice(id)).isEqualTo("10.00");
    }
}
