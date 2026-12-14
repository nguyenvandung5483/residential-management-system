package com.bluemoon;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.service.*;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest @ActiveProfiles({"dev","test"}) @ContextConfiguration(initializers=TestDatabaseGuard.class)
class FeePeriodTimingConcurrencyTest {
    @Autowired FeePeriodService periods;@Autowired FeePeriodTimingService timing;@Autowired FeePeriodPricingService pricing;
    @Autowired FeePeriodBillingContextService context;@Autowired FeeTypeService fees;@Autowired UserRepository users;@Autowired JdbcTemplate jdbc;@Autowired PlatformTransactionManager transactions;
    SessionUser admin,staff;Long id;List<Long> feeIds=new ArrayList<>();TransactionTemplate tx;
    @BeforeEach void setup(){admin=SessionUser.from(users.findByUsername("test_admin").orElseThrow());staff=SessionUser.from(users.findByUsername("test_staff").orElseThrow());tx=new TransactionTemplate(transactions);id=Long.valueOf(periods.create(staff,FeePeriodTestRequests.create(2034,1)).id());jdbc.update("update fee_periods set billing_version=1,due_date='2034-01-20',expected_end_date='2034-01-31' where id=?",id); }
    @AfterEach void cleanup(){jdbc.update("delete from fee_period_timing_changes where fee_period_id=?",id);jdbc.update("delete from period_fee_items where fee_period_id=?",id);jdbc.update("delete from fee_periods where id=?",id);for(var fee:feeIds)jdbc.update("delete from fee_types where id=?",fee);}
    void configurePrices(){for(var code:List.of("SERVICE","MANAGEMENT")){var fee=Long.valueOf(fees.create(admin,new CreateFeeTypeRequest(code,"Concurrency "+code,null)).id());feeIds.add(fee);periods.addItem(staff,id,new AddPeriodFeeItemRequest(fee,new BigDecimal("5000.00")));}}
    UpdatePeriodTimingRequest request(int day){return new UpdatePeriodTimingRequest("0",LocalDate.of(2034,1,day),"Race");}
    List<Integer> race(Callable<?> a,Callable<?> b)throws Exception{var pool=Executors.newFixedThreadPool(2);var ready=new CountDownLatch(2);var start=new CountDownLatch(1);try{var first=pool.submit(()->run(a,ready,start));var second=pool.submit(()->run(b,ready,start));assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();start.countDown();return List.of(first.get(20,TimeUnit.SECONDS),second.get(20,TimeUnit.SECONDS));}finally{start.countDown();pool.shutdownNow();pool.awaitTermination(10,TimeUnit.SECONDS);}}
    int run(Callable<?> action,CountDownLatch ready,CountDownLatch start)throws Exception{ready.countDown();start.await();try{action.call();return 200;}catch(BusinessException e){return e.status().value();}}
    @Test void concurrentEditsProduceOneRevisionAndAudit()throws Exception{assertThat(race(()->timing.update(admin,id,request(25)),()->timing.update(staff,id,request(28)))).containsExactlyInAnyOrder(200,409);assertThat(timing.history(admin,id,0,10).totalElements()).isEqualTo(1);assertThat(timing.detail(admin,id).revision()).isEqualTo("1");}
    @Test void endAndEditSerializeOnOnePeriod()throws Exception{configurePrices();tx.execute(s->pricing.lockForIssuance(admin,id));var results=race(()->periods.close(admin,id),()->timing.update(staff,id,request(28)));assertThat(results.get(0)).isEqualTo(200);assertThat(results.get(1)).isIn(200,409);assertThat(timing.detail(admin,id).canEdit()).isFalse();assertThat(timing.history(admin,id,0,10).totalElements()).isEqualTo(results.get(1)==200?1:0);}
    @Test void timingAndAuditRollbackTogether(){tx.executeWithoutResult(s->{timing.update(staff,id,request(28));s.setRollbackOnly();});assertThat(timing.detail(admin,id).expectedEndDate()).isEqualTo(LocalDate.of(2034,1,31));assertThat(timing.detail(admin,id).revision()).isEqualTo("0");assertThat(timing.history(admin,id,0,10).totalElements()).isZero();}
    @Test void issuancePreparationNeedsOuterTransactionAndRollsBackStartAndPricing(){configurePrices();assertThatThrownBy(()->context.forIssuance(admin,id)).isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);tx.executeWithoutResult(s->{var c=context.forIssuance(admin,id);assertThat(c.timing().dueDate()).isEqualTo(LocalDate.of(2034,1,20));assertThat(c.timing().actualStartedAt()).isNotNull();s.setRollbackOnly();});assertThat(timing.detail(admin,id).actualStartedAt()).isNull();assertThat(periods.detail(admin,id).period().pricingLockedAt()).isNull();}
}
