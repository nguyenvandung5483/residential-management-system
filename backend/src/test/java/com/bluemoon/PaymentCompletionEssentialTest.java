package com.bluemoon;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.invoice.repository.InvoiceRepository;
import com.bluemoon.modules.receipt.dto.*;
import com.bluemoon.modules.receipt.entity.PaymentMethod;
import com.bluemoon.modules.receipt.repository.ReceiptRepository;
import com.bluemoon.modules.receipt.service.PaymentCompletionService;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.*;
import org.springframework.test.context.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest @ActiveProfiles({"dev","test"})
@ContextConfiguration(initializers=TestDatabaseGuard.class)
class PaymentCompletionEssentialTest {
    @Autowired PaymentCompletionService service;
    @Autowired PlatformTransactionManager manager;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired InvoiceRepository invoices;
    @Autowired ReceiptRepository receipts;
    SessionUser admin,staff,resident;
    static final Instant PAID_AT=Instant.parse("2026-12-04T10:00:00.123456789Z");
    <T>T tx(Supplier<T> work){return new TransactionTemplate(manager).execute(s->work.get());}
    @BeforeEach void setup(){tx(()->{
        jdbc.execute((ConnectionCallback<Void>)c->{InvoiceTestFixtures.seed(c);return null;});
        admin=SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        staff=SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        resident=SessionUser.from(users.findByUsername("invoice_old").orElseThrow());
        jdbc.update("UPDATE users SET active=FALSE WHERE id=100002");
        jdbc.update("UPDATE fee_periods SET status='CLOSED',closed_at=NOW(6) WHERE id=100001");
        jdbc.update("INSERT INTO invoices(id,invoice_no,apartment_id,household_id,fee_period_id,responsible_user_id,apartment_code_snapshot,apartment_area_snapshot,payer_name_snapshot,total_amount,issued_by,issued_at) VALUES(100001,'PAY-OLD',100001,100001,100001,100002,'OLD-01',80,'Original payer',960000,100001,'2026-12-01')");
        jdbc.update("INSERT INTO invoice_items(invoice_id,fee_type_id,fee_name_snapshot,unit_snapshot,area_snapshot,unit_price_snapshot,amount) VALUES(100001,100001,'Service frozen','VND/M2/MONTH',80,5000.25,400020),(100001,100002,'Management frozen','VND/M2/MONTH',80,6999.75,559980)");
        return null;
    });}
    @AfterEach void cleanup(){tx(()->{
        for(String sql:List.of("DELETE FROM receipts", "DELETE FROM invoice_items", "DELETE FROM invoices",
                "DELETE FROM period_fee_items", "DELETE FROM fee_periods", "DELETE FROM fee_types WHERE code IN ('SERVICE','MANAGEMENT')",
                "DELETE FROM residence_registrations", "DELETE FROM residents", "DELETE FROM households", "DELETE FROM apartments"))jdbc.update(sql);
        jdbc.update("UPDATE users SET full_name=? WHERE id=?",admin.fullName(),admin.id());
        jdbc.update("DELETE FROM users WHERE id BETWEEN 100001 AND 100004");return null;
    });}
    CompleteInvoicePaymentCommand cmd(String key,PaymentMethod method,String source){return new CompleteInvoicePaymentCommand(100001L,
            new BigDecimal("960000"),method,key,method==PaymentMethod.CASH?"CASH_COUNTER":"BANK_X",source,"Actual depositor",PAID_AT,"Collected in full");}
    void code(String expected,Runnable work){assertThatThrownBy(work::run).isInstanceOfSatisfying(BusinessException.class,e->assertThat(e.code()).isEqualTo(expected));}

    @Test void exactCashAndRetryKeepHistoricalOwnerAndSnapshotsEvenForClosedPeriod(){
        var c=cmd("cash-1",PaymentMethod.CASH,null);
        var first=tx(()->service.complete(c,admin));
        jdbc.update("UPDATE users SET full_name='Renamed after payment' WHERE id=?",admin.id());
        var retry=tx(()->service.complete(c,admin));
        assertThat(first.replay()).isFalse();assertThat(retry.replay()).isTrue();assertThat(retry.receiptId()).isEqualTo(first.receiptId());
        assertThat(jdbc.queryForObject("SELECT status FROM invoices",String.class)).isEqualTo("PAID");
        assertThat(jdbc.queryForMap("SELECT responsible_user_id,payer_name_snapshot,total_amount,apartment_code_snapshot FROM invoices"))
                .containsEntry("responsible_user_id",100002L).containsEntry("payer_name_snapshot","Original payer")
                .containsEntry("total_amount",new BigDecimal("960000")).containsEntry("apartment_code_snapshot","OLD-01");
        tx(()->{var r=receipts.findById(first.receiptId()).orElseThrow();
            assertThat(r.getPayerUser().getId()).isEqualTo(100002);assertThat(r.getPayerNameSnapshot()).isEqualTo("Actual depositor");
            assertThat(r.getConfirmedBy().getId()).isEqualTo(admin.id());assertThat(r.getItemsSnapshot()).hasSize(2);
            assertThat(r.getConfirmedByNameSnapshot()).isEqualTo(admin.fullName());
            assertThat(r.getItemsSnapshot().get(0).unitPrice()).isEqualByComparingTo("5000.25");
            assertThat(r.getPaidAt()).isEqualTo(PAID_AT.truncatedTo(java.time.temporal.ChronoUnit.MICROS));return null;});
    }
    @Test void rejectsWrongOrFractionalAmountsWithoutWrites(){
        var c=cmd("wrong",PaymentMethod.CASH,null);
        for(var amount:List.of("959999","960001","960000.1")){
            var invalid=new CompleteInvoicePaymentCommand(c.invoiceId(),new BigDecimal(amount),c.paymentMethod(),c.requestId(),c.paymentChannel(),null,c.payerName(),c.paidAt(),c.note());
            code(amount.contains(".")?"PAYMENT_INVALID":"PAYMENT_AMOUNT_MISMATCH",()->tx(()->service.complete(invalid,admin)));
        }
        assertUnpaid();
    }
    void assertUnpaid(){assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM receipts",Integer.class)).isZero();assertThat(jdbc.queryForObject("SELECT status FROM invoices",String.class)).isEqualTo("UNPAID");}
    @Test void boundaryAndCashAuthorizationAreMandatory(){
        var c=cmd("unauthorized",PaymentMethod.CASH,null);
        assertThatThrownBy(()->service.complete(c,admin)).isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);
        code("UNAUTHENTICATED",()->tx(()->service.complete(c,null)));
        jdbc.update("UPDATE users SET active=TRUE WHERE id=100002");
        code("FORBIDDEN",()->tx(()->service.complete(c,resident)));assertUnpaid();
    }
    @Test void rollbackAfterCompletionAndDatabaseInsertFailureLeaveNoPartialPayment(){
        var c=cmd("rollback",PaymentMethod.CASH,null);
        assertThatThrownBy(()->tx(()->{service.complete(c,admin);throw new IllegalStateException("outer failure");})).hasMessage("outer failure");assertUnpaid();
        // Fail the receipt INSERT inside the service, without a production failure hook.
        jdbc.execute("ALTER TABLE receipts ADD CONSTRAINT chk_receipt_test_failure CHECK(amount<960000)");
        try {assertThatThrownBy(()->tx(()->service.complete(c,admin))).isInstanceOf(RuntimeException.class);assertUnpaid();}
        finally {jdbc.execute("ALTER TABLE receipts DROP CHECK chk_receipt_test_failure");}
    }
    @Test void bankIdentityDistinguishesReplayFromSecondRealTransfer(){
        var first=tx(()->service.complete(cmd("qr-1",PaymentMethod.QR,"bank-tx-1"),null));
        var replay=tx(()->service.complete(cmd("webhook-redelivery",PaymentMethod.QR,"bank-tx-1"),null));
        assertThat(replay.replay()).isTrue();assertThat(replay.receiptId()).isEqualTo(first.receiptId());
        code("INVOICE_ALREADY_PAID",()->tx(()->service.complete(cmd("qr-1",PaymentMethod.QR,"bank-tx-2"),null)));
        code("INVOICE_ALREADY_PAID",()->tx(()->service.complete(cmd("cash-other",PaymentMethod.CASH,null),staff)));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM receipts",Integer.class)).isEqualTo(1);
    }
    List<Object> concurrent(boolean sameTransfer)throws Exception{
        var ready=new CountDownLatch(2);var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try {var jobs=new ArrayList<Future<Object>>();for(int n=0;n<2;n++){
            final int index=n;jobs.add(pool.submit(()->{try{return tx(()->{
                // Both transactions load UNPAID before either wins the invoice lock.
                invoices.findById(100001L).orElseThrow();ready.countDown();
                try {if(!start.await(10,TimeUnit.SECONDS))throw new IllegalStateException("barrier timeout");}catch(InterruptedException e){throw new RuntimeException(e);}
                return service.complete(cmd("parallel-"+index,PaymentMethod.QR,sameTransfer?"bank-same":"bank-"+index),null);
            });}catch(BusinessException e){return e.code();}}));
        }
        assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();start.countDown();
        return List.of(jobs.get(0).get(20,TimeUnit.SECONDS),jobs.get(1).get(20,TimeUnit.SECONDS));
        }finally{start.countDown();pool.shutdownNow();}
    }
    @Test void concurrentRetryHasOneReceiptAndOneReplayDespiteStalePersistenceContext()throws Exception{
        var results=concurrent(true);assertThat(results).allMatch(PaymentCompletionResult.class::isInstance);
        assertThat(results.stream().map(PaymentCompletionResult.class::cast).filter(PaymentCompletionResult::replay).count()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM receipts",Integer.class)).isEqualTo(1);
    }
    @Test void concurrentDifferentTransfersYieldOneSuccessAndAnExplicitSecondPaymentConflict()throws Exception{
        var results=concurrent(false);assertThat(results).contains("INVOICE_ALREADY_PAID");
        assertThat(results.stream().filter(PaymentCompletionResult.class::isInstance).count()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM receipts",Integer.class)).isEqualTo(1);
    }
}
