package com.bluemoon;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.invoice.repository.InvoiceRepository;
import com.bluemoon.modules.receipt.dto.*;
import com.bluemoon.modules.receipt.service.CashPaymentService;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.*;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles({"dev","test"})
@ContextConfiguration(initializers=TestDatabaseGuard.class)
class CashPaymentEssentialTest {
    @Autowired CashPaymentService service;
    @Autowired com.bluemoon.modules.fee.service.FeePeriodService periods;
    @Autowired PlatformTransactionManager manager;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired InvoiceRepository invoices;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;
    SessionUser admin,staff,resident;
    <T>T tx(Supplier<T> work){return new TransactionTemplate(manager).execute(s->work.get());}
    @BeforeEach void setup(){tx(()->{
        jdbc.execute((ConnectionCallback<Void>)c->{InvoiceTestFixtures.seed(c);return null;});
        admin=SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        staff=SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        resident=SessionUser.from(users.findByUsername("invoice_old").orElseThrow());

        jdbc.update("UPDATE fee_periods SET status='CLOSED',closed_at=NOW(6),due_date='2026-01-20' WHERE id=100001");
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

    CashPaymentRequest request(String key){return new CashPaymentRequest(key,true);}
    void code(String expected,Runnable work){assertThatThrownBy(work::run).isInstanceOfSatisfying(BusinessException.class,e->assertThat(e.code()).isEqualTo(expected));}
    record Login(MockHttpSession session,String header,String token){}
    Login login(String username,String password)throws Exception{
        var response=mvc.perform(get("/api/auth/csrf")).andReturn();
        var session=(MockHttpSession)response.getRequest().getSession();var csrf=mapper.readTree(response.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session).header(csrf.get("headerName").asText(),csrf.get("token").asText())
                .contentType("application/json").content(mapper.writeValueAsString(Map.of("username",username,"password",password)))).andExpect(status().isOk());
        var fresh=mvc.perform(get("/api/auth/csrf").session(session)).andReturn();var token=mapper.readTree(fresh.getResponse().getContentAsString());
        return new Login(session,token.get("headerName").asText(),token.get("token").asText());
    }
    @Test void endpointRequiresAuthenticationManagementCsrfAndExplicitConfirmation()throws Exception{
        String path="/api/invoices/100001/cash-payment",body="{\"requestId\":\"api-1\",\"confirmed\":true}";
        var anonymous=mvc.perform(get("/api/auth/csrf")).andReturn();var csrf=mapper.readTree(anonymous.getResponse().getContentAsString());
        mvc.perform(post(path).session((MockHttpSession)anonymous.getRequest().getSession()).header(csrf.get("headerName").asText(),csrf.get("token").asText()).contentType("application/json").content(body)).andExpect(status().isUnauthorized());
        jdbc.update("UPDATE users SET password_hash=? WHERE id=100003",encoder.encode("Resident-Test-2026"));
        var user=login("invoice_new","Resident-Test-2026");
        mvc.perform(post(path).session(user.session()).header(user.header(),user.token()).contentType("application/json").content(body)).andExpect(status().isForbidden());
        var manager=login("test_admin","Admin-Test-Only-2026");
        mvc.perform(post(path).session(manager.session()).contentType("application/json").content(body)).andExpect(status().isForbidden());
        mvc.perform(post(path).session(manager.session()).header(manager.header(),manager.token()).contentType("application/json").content(body.replace("true","false"))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/invoices/999999/cash-payment").session(manager.session()).header(manager.header(),manager.token()).contentType("application/json").content(body)).andExpect(status().isNotFound());
        assertUnpaid();
        var employee=login("test_staff","Staff-Test-Only-2026");
        mvc.perform(post(path).session(employee.session()).header(employee.header(),employee.token()).contentType("application/json")
                .content("{\"requestId\":\"staff-api\",\"confirmed\":true,\"amount\":1,\"payerName\":\"Fake\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.amount").value("960000")).andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.receiptCode").isNotEmpty());
        assertThat(jdbc.queryForObject("SELECT confirmed_by FROM receipts",Long.class)).isEqualTo(staff.id());
        assertThat(jdbc.queryForObject("SELECT payer_name_snapshot FROM receipts",String.class)).isEqualTo("Original payer");
    }
    @Test void serverAssignedTimeIsStableOnRetryAndHistoricalResponsibilityNeverMoves(){
        jdbc.update("UPDATE users SET active=FALSE WHERE id=100002");
        var first=service.collect(admin,100001L,request("cash-retry"));
        var replay=service.collect(admin,100001L,request("cash-retry"));
        assertThat(replay.replay()).isTrue();assertThat(replay.paidAt()).isEqualTo(first.paidAt());assertThat(replay.receiptId()).isEqualTo(first.receiptId());
        assertThat(jdbc.queryForObject("SELECT responsible_user_id FROM invoices",Long.class)).isEqualTo(100002);
        assertThat(jdbc.queryForObject("SELECT payer_user_id FROM receipts",Long.class)).isEqualTo(100002);
        code("INVOICE_ALREADY_PAID",()->service.collect(staff,100001L,request("second-collection")));
        code("PAYMENT_RETRY_CONFLICT",()->service.collect(staff,100001L,request("cash-retry")));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM receipts",Integer.class)).isEqualTo(1);
    }
    void assertUnpaid(){assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM receipts",Integer.class)).isZero();assertThat(jdbc.queryForObject("SELECT status FROM invoices",String.class)).isEqualTo("UNPAID");}
    @Test void outerFailureAndReceiptInsertFailureRollbackTheWholeCashOperation(){
        assertThatThrownBy(()->tx(()->{service.collect(admin,100001L,request("rollback"));throw new IllegalStateException("caller failed");})).hasMessage("caller failed");assertUnpaid();
        jdbc.execute("ALTER TABLE receipts ADD CONSTRAINT chk_cash_test_failure CHECK(amount<960000)");
        try{assertThatThrownBy(()->service.collect(admin,100001L,request("insert-fail"))).isInstanceOf(RuntimeException.class);assertUnpaid();}
        finally{jdbc.execute("ALTER TABLE receipts DROP CHECK chk_cash_test_failure");}
        code("FORBIDDEN",()->service.collect(resident,100001L,request("resident-service")));
        code("CASH_CONFIRMATION_REQUIRED",()->service.collect(admin,100001L,new CashPaymentRequest("no-check",false)));
    }
    List<Object> parallel(boolean sameRequest)throws Exception{
        var ready=new CountDownLatch(2);var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try{var jobs=new ArrayList<Future<Object>>();for(int n=0;n<2;n++){
            final int index=n;jobs.add(pool.submit(()->{try{return tx(()->{
                invoices.findById(100001L).orElseThrow();ready.countDown();
                try{if(!start.await(10,TimeUnit.SECONDS))throw new IllegalStateException("barrier timeout");}catch(InterruptedException e){throw new RuntimeException(e);}
                return service.collect(sameRequest||index==0?admin:staff,100001L,request(sameRequest?"same-cash":"cash-"+index));
            });}catch(BusinessException e){return e.code();}}));
        }assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();start.countDown();return List.of(jobs.get(0).get(20,TimeUnit.SECONDS),jobs.get(1).get(20,TimeUnit.SECONDS));
        }finally{start.countDown();pool.shutdownNow();}
    }
    @Test void concurrentRetryReturnsOneReceiptAndOneReplay()throws Exception{
        var results=parallel(true);assertThat(results).allMatch(CashPaymentResponse.class::isInstance);
        assertThat(results.stream().map(CashPaymentResponse.class::cast).filter(CashPaymentResponse::replay).count()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM receipts",Integer.class)).isEqualTo(1);
    }
    @Test void concurrentDifferentCollectionsHaveOnlyOneWinner()throws Exception{
        var results=parallel(false);assertThat(results).contains("INVOICE_ALREADY_PAID");
        assertThat(results.stream().filter(CashPaymentResponse.class::isInstance).count()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM receipts",Integer.class)).isEqualTo(1);
    }
    void collectingPeriod() {
        jdbc.update("UPDATE fee_periods SET status='OPEN',closed_at=NULL,pricing_locked_at='2026-12-01 00:00:00',collection_started_at='2026-12-01 00:00:00' WHERE id=100001");
    }
    @Test void pauseAndResumePreserveInvoicesAndRollbackAndAllowReceiptReplay() {
        collectingPeriod();
        var started=jdbc.queryForObject("SELECT collection_started_at FROM fee_periods WHERE id=100001",java.sql.Timestamp.class);
        assertThatThrownBy(()->tx(()->{periods.changeCollectionPause(admin,100001L,true);throw new IllegalStateException("rollback pause");})).hasMessage("rollback pause");
        assertThat(jdbc.queryForObject("SELECT collection_paused FROM fee_periods WHERE id=100001",Boolean.class)).isFalse();
        assertThat(periods.changeCollectionPause(staff,100001L,true).displayState()).isEqualTo("PAUSED");
        assertThat(periods.changeCollectionPause(staff,100001L,true).displayState()).isEqualTo("PAUSED");
        code("FEE_PERIOD_PAUSED",()->service.collect(admin,100001L,request("paused-cash")));
        assertUnpaid();
        assertThat(periods.statistics(admin)).containsEntry("paused",1L).containsEntry("collecting",0L);
        assertThat(periods.list(admin,"",null,null,"","PAUSED",0,20,"year,desc").items()).hasSize(1);
        assertThat(periods.changeCollectionPause(staff,100001L,false).displayState()).isEqualTo("COLLECTING");
        assertThat(jdbc.queryForObject("SELECT collection_started_at FROM fee_periods WHERE id=100001",java.sql.Timestamp.class)).isEqualTo(started);
        var paid=service.collect(admin,100001L,request("paused-cash"));
        periods.changeCollectionPause(admin,100001L,true);
        assertThat(service.collect(admin,100001L,request("paused-cash")).receiptId()).isEqualTo(paid.receiptId());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM receipts",Integer.class)).isEqualTo(1);
        periods.close(admin,100001L);
        assertThat(jdbc.queryForObject("SELECT collection_paused FROM fee_periods WHERE id=100001",Boolean.class)).isFalse();
        code("FEE_PERIOD_CLOSED",()->periods.changeCollectionPause(admin,100001L,false));
    }
    @Test void pauseEndpointsEnforceRoleCsrfAndStartedState()throws Exception {
        collectingPeriod();
        var manager=login("test_staff","Staff-Test-Only-2026");
        for(String action:List.of("pause","resume")) {
            String path="/api/fee-periods/100001/"+action;
            mvc.perform(post(path).session(manager.session()).contentType("application/json").content("{}")).andExpect(status().isForbidden());
            mvc.perform(post(path).session(manager.session()).header(manager.header(),manager.token()).contentType("application/json").content("{}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.displayState").value(action.equals("pause")?"PAUSED":"COLLECTING"));
            code("FORBIDDEN",()->periods.changeCollectionPause(resident,100001L,action.equals("pause")));
        }
        code("FEE_PERIOD_NOT_STARTED",()->periods.changeCollectionPause(admin,100002L,true));
        code("UNAUTHENTICATED",()->periods.changeCollectionPause(null,100001L,true));
    }
    @Test void concurrentPauseHoldsCashUntilCommitThenRejectsWithoutWrites()throws Exception {
        collectingPeriod();
        var paused=new CountDownLatch(1);var release=new CountDownLatch(1);var cashStarted=new CountDownLatch(1);
        var pool=Executors.newFixedThreadPool(2);
        try {
            var pause=pool.submit(()->tx(()->{
                periods.changeCollectionPause(admin,100001L,true);paused.countDown();
                try {if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("pause timeout");}
                catch(InterruptedException e){throw new RuntimeException(e);}return true;
            }));
            assertThat(paused.await(10,TimeUnit.SECONDS)).isTrue();
            var cash=pool.submit(()->{cashStarted.countDown();code("FEE_PERIOD_PAUSED",()->service.collect(staff,100001L,request("race-pause")));return true;});
            assertThat(cashStarted.await(10,TimeUnit.SECONDS)).isTrue();
            assertThatThrownBy(()->cash.get(200,TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            release.countDown();assertThat(pause.get(10,TimeUnit.SECONDS)).isTrue();assertThat(cash.get(10,TimeUnit.SECONDS)).isTrue();
            assertUnpaid();
        } finally {release.countDown();pool.shutdownNow();}
    }
}
