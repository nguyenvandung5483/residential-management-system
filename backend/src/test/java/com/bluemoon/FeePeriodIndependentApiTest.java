package com.bluemoon;
import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.modules.fee.service.*;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles({"dev","test"}) @ContextConfiguration(initializers=TestDatabaseGuard.class) @Transactional
class FeePeriodIndependentApiTest {
    @Autowired MockMvc mvc;@Autowired ObjectMapper mapper;@Autowired FeePeriodService periods;@Autowired FeeTypeService fees;@Autowired FeePeriodPricingService pricing;@Autowired UserRepository users;@Autowired JdbcTemplate jdbc;@Autowired PasswordEncoder passwords;
    MockHttpSession admin,staff,resident;SessionUser actor;Long id;
    @BeforeEach void setup()throws Exception {
        admin=login("test_admin","Admin-Test-Only-2026");staff=login("test_staff","Staff-Test-Only-2026");actor=SessionUser.from(users.findByUsername("test_admin").orElseThrow());id=Long.valueOf(periods.create(actor,FeePeriodTestRequests.create(2031,12)).id());
        String name="independent_"+UUID.randomUUID().toString().substring(0,8);jdbc.update("insert into users(username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values(?,?,'Resident test','RESIDENT',true,0,now(6),now(6))",name,passwords.encode("Resident-Test-Only-2026"));resident=login(name,"Resident-Test-Only-2026");
    }
    @Test void creatingRequiresBothDatesAndValidatesOrderWithoutSettings()throws Exception {
        write(admin,post("/api/fee-periods"),Map.of("year",2033,"month",1,"name","Missing dates")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.dueDate").exists());
        write(staff,post("/api/fee-periods"),Map.of("year",2033,"month",1,"name","Invalid order","dueDate","2033-01-25","expectedEndDate","2033-01-24")).andExpect(status().isBadRequest());
        write(staff,post("/api/fee-periods"),Map.of("year",2033,"month",1,"name","Independent","dueDate","2033-02-01","expectedEndDate","2033-02-02")).andExpect(status().isCreated()).andExpect(jsonPath("$.dueDate").value("2033-02-01")).andExpect(jsonPath("$.pricingLockedAt").isEmpty());
    }
    @Test void retiredCalendarEndpointsRemainUnavailableAndRealStartRequiresPricing()throws Exception {
        mvc.perform(get("/api/billing-settings").session(admin)).andExpect(status().isNotFound());mvc.perform(get("/api/fee-periods/"+id+"/schedule").session(admin)).andExpect(status().isNotFound());
        write(admin,post("/api/fee-periods/"+id+"/schedule"),Map.of("expectedVersionId","1")).andExpect(status().isNotFound());
        write(admin,post("/api/fee-periods/"+id+"/start"),Map.of()).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("FEE_PERIOD_PRICING_EMPTY"));
    }
    @Test void timingPermissionsCsrfAndActiveDeadlineAreCheckedByBackend()throws Exception {
        String path="/api/fee-periods/"+id+"/timing";
        mvc.perform(get(path).session(resident)).andExpect(status().isForbidden());mvc.perform(get(path+"/history").session(resident)).andExpect(status().isForbidden());
        write(resident,put(path),Map.of("expectedRevision","0","dueDate","2032-01-21","expectedEndDate","2032-01-31")).andExpect(status().isForbidden());mvc.perform(put(path).session(admin).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        write(staff,put(path),Map.of("expectedRevision","0","dueDate","2032-01-21","expectedEndDate","2032-02-01")).andExpect(status().isOk()).andExpect(jsonPath("$.dueDate").value("2032-01-21"));
        for(String code:List.of("SERVICE","MANAGEMENT")){Long fee=Long.valueOf(fees.create(actor,new CreateFeeTypeRequest(code,code,null)).id());periods.addItem(actor,id,new AddPeriodFeeItemRequest(fee,new java.math.BigDecimal("5000")));}pricing.lockForIssuance(actor,id);
        write(admin,put(path),Map.of("expectedRevision","1","dueDate","2032-01-22","expectedEndDate","2032-02-02")).andExpect(status().isConflict());
        write(staff,put(path),Map.of("expectedRevision","1","expectedEndDate","2032-02-02")).andExpect(status().isOk());
    }
    MockHttpSession login(String user,String password)throws Exception {var r=mvc.perform(get("/api/auth/csrf")).andReturn();var s=(MockHttpSession)r.getRequest().getSession();var t=mapper.readTree(r.getResponse().getContentAsString());mvc.perform(post("/api/auth/login").session(s).header(t.get("headerName").asText(),t.get("token").asText()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("username",user,"password",password)))).andExpect(status().isOk());return s;}
    ResultActions write(MockHttpSession s,MockHttpServletRequestBuilder r,Map<String,?> body)throws Exception {var t=mapper.readTree(mvc.perform(get("/api/auth/csrf").session(s)).andReturn().getResponse().getContentAsString());return mvc.perform(r.session(s).header(t.get("headerName").asText(),t.get("token").asText()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)));}
}
