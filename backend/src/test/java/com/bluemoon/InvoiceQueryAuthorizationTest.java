package com.bluemoon;

import com.bluemoon.modules.invoice.service.InvoiceQueryService;
import com.bluemoon.modules.user.entity.Role;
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
import java.util.Map;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Essential Task 07 access checks only; ordinary search/filter/paging acceptance is manual. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev","test"})
@ContextConfiguration(initializers=TestDatabaseGuard.class)
@Transactional
class InvoiceQueryAuthorizationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;
    @Autowired UserRepository users;
    @Autowired InvoiceQueryService queries;

    @BeforeEach void setup() {
        jdbc.execute((ConnectionCallback<Void>)c->{InvoiceTestFixtures.seed(c);return null;});
        jdbc.update("UPDATE users SET password_hash=? WHERE id BETWEEN 100001 AND 100004",encoder.encode("Invoice-Read-Test-2026"));
        // Both invoices belong to the SAME household/apartment; current household owner is 100003.
        // The historical invoice remains the liability of 100002, without requiring current ownership.
        jdbc.update("INSERT INTO invoices(id,invoice_no,apartment_id,household_id,fee_period_id,responsible_user_id,apartment_code_snapshot,apartment_area_snapshot,payer_name_snapshot,total_amount,issued_by,issued_at) VALUES(100001,'OLD-ONLY',100001,100002,100001,100002,'OLD-APT',80,'Historical payer',400000,100001,'2026-12-01'),(100002,'NEW-ONLY',100001,100002,100002,100003,'NEW-APT',80,'New payer',560000,100001,'2026-12-02')");
        jdbc.update("INSERT INTO invoice_items(id,invoice_id,fee_type_id,fee_name_snapshot,unit_snapshot,area_snapshot,unit_price_snapshot,amount) VALUES(100001,100001,100001,'Old service','VND/M2/MONTH',80,5000,400000),(100002,100002,100002,'New management','VND/M2/MONTH',80,7000,560000)");
    }
    MockHttpSession login(String username,String password)throws Exception {
        var r=mvc.perform(get("/api/auth/csrf")).andReturn();
        var session=(MockHttpSession)r.getRequest().getSession();var token=mapper.readTree(r.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session).header(token.get("headerName").asText(),token.get("token").asText())
                .contentType("application/json").content(mapper.writeValueAsString(Map.of("username",username,"password",password)))).andExpect(status().isOk());
        return session;
    }
    MockHttpSession resident(String username)throws Exception{return login(username,"Invoice-Read-Test-2026");}

    @Test void adminAndStaffCanReadBothInvoicesAndAuxiliaryLines()throws Exception {
        for(var session:new MockHttpSession[]{resident("invoice_admin"),login("test_staff","Staff-Test-Only-2026")}) {
            mvc.perform(get("/api/invoices").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2));
            for(long id:new long[]{100001,100002}) {
                mvc.perform(get("/api/invoices/"+id).session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1));
                mvc.perform(get("/api/invoices/"+id+"/items").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
            }
        }
    }
    @Test void oldPayerKeepsAccessWithoutCurrentHouseholdOwnershipAndCannotExpandFilters()throws Exception {
        var session=resident("invoice_old");
        mvc.perform(get("/api/invoices").session(session).param("householdId","100002").param("apartmentId","100001"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value("100001")).andExpect(jsonPath("$.items[0].responsibleUserId").value("100002"));
        mvc.perform(get("/api/invoices").session(session).param("q","NEW-ONLY"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/invoices").session(session).param("feePeriodId","100002"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/invoices/100001").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/invoices/100001/items").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/invoices/100002").session(session)).andExpect(status().isNotFound());
    }
    @Test void newHeadOfSameHouseholdCannotSeeHistoricalInvoiceOrItems()throws Exception {
        var session=resident("invoice_new");
        mvc.perform(get("/api/invoices").session(session).param("householdId","100002"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].id").value("100002"));
        for(String path:new String[]{"/api/invoices/100001","/api/invoices/100001/items","/api/invoices/999999"})
            mvc.perform(get(path).session(session)).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("INVOICE_NOT_FOUND"));
    }
    @Test void unrelatedResidentCannotReadThroughListDetailOrItems()throws Exception {
        var session=resident("invoice_other");
        mvc.perform(get("/api/invoices").session(session).param("q","OLD").param("apartmentId","100001").param("householdId","100002"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0)).andExpect(jsonPath("$.items.length()").value(0));
        mvc.perform(get("/api/invoices/100001").session(session)).andExpect(status().isNotFound());
        mvc.perform(get("/api/invoices/100001/items").session(session)).andExpect(status().isNotFound());
    }
    @Test void anonymousCannotReadAnyInvoiceEndpoint()throws Exception {
        for(String path:new String[]{"/api/invoices","/api/invoices/100001","/api/invoices/100001/items"})
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
    }
    @Test void directServiceRejectsForgedRoleAndStaleSession()throws Exception {
        var account=users.findByUsername("invoice_old").orElseThrow();var actor=SessionUser.from(account);
        var forged=new SessionUser(actor.id(),actor.username(),actor.fullName(),Role.ADMIN,actor.authVersion());
        assertThatThrownBy(()->queries.detail(forged,100001L)).isInstanceOfSatisfying(com.bluemoon.common.exception.BusinessException.class,e->assertThat(e.code()).isEqualTo("UNAUTHENTICATED"));
        var session=resident("invoice_old");
        account.changeActive(false);users.flush();
        assertThatThrownBy(()->queries.detail(actor,100001L)).isInstanceOfSatisfying(com.bluemoon.common.exception.BusinessException.class,e->assertThat(e.code()).isEqualTo("UNAUTHENTICATED"));
        mvc.perform(get("/api/invoices").session(session)).andExpect(status().isUnauthorized());
    }
}
