package com.bluemoon;

import com.bluemoon.modules.invoice.statistics.*;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.*;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Isolated invoice-state fixtures only, not evidence of real Phase 12 settlement. */
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles({"dev","test"})
@ContextConfiguration(initializers=TestDatabaseGuard.class) @Transactional
class InvoiceStatisticsEssentialTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired InvoiceStatisticsService service;
    @Autowired UserRepository users;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;
    SessionUser admin;
    @BeforeEach void setup() {
        jdbc.execute((ConnectionCallback<Void>)c->{InvoiceTestFixtures.seed(c);return null;});
        admin=SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        jdbc.update("UPDATE users SET password_hash=? WHERE id=100002",encoder.encode("Stats-Read-Test-2026"));
        var today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        jdbc.update("UPDATE fee_periods SET due_date=? WHERE id=100001",today.minusDays(1));
        jdbc.update("UPDATE fee_periods SET due_date=? WHERE id=100002",today);
        jdbc.update("INSERT INTO fee_periods(id,year,month,name,created_by,due_date,expected_end_date) VALUES(100003,2027,3,'Empty',100001,'2027-03-20','2027-03-31')");
        jdbc.update("INSERT INTO invoices(id,invoice_no,apartment_id,household_id,fee_period_id,responsible_user_id,apartment_code_snapshot,apartment_area_snapshot,payer_name_snapshot,total_amount,status,issued_by,issued_at) VALUES(100001,'STAT-PAID',100001,100001,100001,100002,'OLD',80,'Old payer',400000,'PAID',100001,'2026-12-01'),(100002,'STAT-UNPAID',100001,100002,100002,100003,'NEW',80,'New payer',560000,'UNPAID',100001,'2026-12-01'),(100003,'STAT-OVERDUE',100002,100003,100001,100004,'OTHER',80,'Other payer',960000,'UNPAID',100001,'2026-12-01')");
        for(int n=0;n<3;n++)for(long fee:new long[]{100001,100002}) {
            int price=new int[]{2500,3500,6000}[n];
            jdbc.update("INSERT INTO invoice_items(invoice_id,fee_type_id,fee_name_snapshot,unit_snapshot,area_snapshot,unit_price_snapshot,amount) VALUES(?,?,'Snapshot','VND/M2/MONTH',80,?,?)",100001+n,fee,price,price*80);
        }
    }
    @Test void aggregatesAmountsAndCountsOncePerInvoiceAndUsesWeightedRate() {
        var all=service.summary(admin,null);
        assertThat(all.periods()).hasSize(3);
        var t=all.totals();
        assertThat(t.totalAmount()).isEqualTo("1920000");assertThat(t.paidAmount()).isEqualTo("400000");
        assertThat(t.unpaidAmount()).isEqualTo("1520000");assertThat(t.overdueAmount()).isEqualTo("960000");
        assertThat(t.invoiceCount()).isEqualTo(3);assertThat(t.paidCount()).isEqualTo(1);assertThat(t.unpaidCount()).isEqualTo(2);assertThat(t.overdueCount()).isEqualTo(1);
        assertThat(t.collectionRate()).isEqualTo("20.83");
        var selected=service.summary(admin,100001L).totals();
        assertThat(selected.totalAmount()).isEqualTo("1360000");assertThat(selected.collectionRate()).isEqualTo("29.41");
        assertThat(selected.invoiceCount()).isEqualTo(2);
    }
    @Test void zeroDenominatorAndLargeTotalsRemainExact() throws Exception {
        var empty=service.summary(admin,100003L).totals();
        assertThat(empty.totalAmount()).isEqualTo("0");assertThat(empty.collectionRate()).isEqualTo("0.00");assertThat(empty.invoiceCount()).isZero();
        var large=InvoiceStatisticsResponse.Totals.of(new BigDecimal("999999999999999999"),new BigDecimal("999999999999999999"),BigDecimal.ZERO,BigDecimal.ZERO,1,1,0,0);
        assertThat(large.collectionRate()).isEqualTo("100.00");
        var json=mapper.readTree(mapper.writeValueAsString(large));
        assertThat(json.get("totalAmount").isTextual()).isTrue();assertThat(json.get("totalAmount").asText()).isEqualTo("999999999999999999");
    }
    MockHttpSession login(String user,String password)throws Exception {
        var r=mvc.perform(get("/api/auth/csrf")).andReturn();var session=(MockHttpSession)r.getRequest().getSession();var token=mapper.readTree(r.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session).header(token.get("headerName").asText(),token.get("token").asText()).contentType("application/json")
                .content(mapper.writeValueAsString(Map.of("username",user,"password",password)))).andExpect(status().isOk());return session;
    }
    @Test void onlyManagementCanAccessWholeBuildingStatistics()throws Exception {
        mvc.perform(get("/api/invoice-statistics")).andExpect(status().isUnauthorized());
        var resident=login("invoice_old","Stats-Read-Test-2026");
        mvc.perform(get("/api/invoice-statistics").session(resident)).andExpect(status().isForbidden());
        mvc.perform(get("/api/invoice-statistics").param("feePeriodId","100001").session(resident)).andExpect(status().isForbidden());
        for(var session:new MockHttpSession[]{login("test_admin","Admin-Test-Only-2026"),login("test_staff","Staff-Test-Only-2026")})
            mvc.perform(get("/api/invoice-statistics").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.totals.totalAmount").value("1920000"));
        var actor=SessionUser.from(users.findByUsername("invoice_old").orElseThrow());
        assertThatThrownBy(()->service.summary(actor,null)).isInstanceOfSatisfying(com.bluemoon.common.exception.BusinessException.class,e->assertThat(e.code()).isEqualTo("FORBIDDEN"));
    }
}
