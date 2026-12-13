package com.bluemoon;

import com.bluemoon.modules.vehicle.service.VehicleService;
import com.bluemoon.modules.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.util.Map;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.*;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
@Transactional
class VehicleRequestIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired VehicleService service;
    @Autowired UserRepository users;
    @Autowired EntityManager em;
    MockHttpSession admin, staff, resident;
    @BeforeEach void setup() throws Exception {
        jdbc.execute((ConnectionCallback<Void>) c -> { InvoiceTestFixtures.seed(c); return null; });
        jdbc.update("UPDATE users SET password_hash=? WHERE id=100003", encoder.encode("Resident-Test-Only-2026"));
        jdbc.update("INSERT INTO residents(household_id,full_name,birth_date,gender,identity_number,relationship,active,created_at,updated_at) VALUES(100002,'Nguyen Vehicle Head','1980-01-01','MALE','099999100002','HEAD',TRUE,NOW(6),NOW(6))");
        admin = login("test_admin", "Admin-Test-Only-2026");
        staff = login("test_staff", "Staff-Test-Only-2026");
        resident = login("invoice_new", "Resident-Test-Only-2026");
    }
    MockHttpSession login(String username, String password) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession();
        var csrf = mapper.readTree(result.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session).header(csrf.get("headerName").asText(), csrf.get("token").asText())
            .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("username",username,"password",password))))
            .andExpect(status().isOk());
        return session;
    }
    ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        var csrf = mapper.readTree(mvc.perform(get("/api/auth/csrf").session(session)).andReturn().getResponse().getContentAsString());
        return mvc.perform(request.session(session).header(csrf.get("headerName").asText(),csrf.get("token").asText())
            .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)));
    }
    Map<String,Object> body(String plate) {
        return Map.of("householdId",100002,"licensePlate",plate,"vehicleType","MOTORBIKE","startDate","2026-12-01");
    }
    String create() throws Exception {
        return mapper.readTree(write(staff, post("/api/vehicles"), body("29a-123.45")).andExpect(status().isCreated())
            .andExpect(jsonPath("$.licensePlate").value("29A12345")).andReturn().getResponse().getContentAsString()).get("id").asText();
    }


    long latestRequest() { return jdbc.queryForObject("select max(id) from residence_requests where request_type in ('REGISTER_VEHICLE','STOP_VEHICLE')",Long.class); }
    @Test void residentCanSubmitFutureRegistrationAndManagementCanApproveIt() throws Exception {
        String future = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(10).toString();
        write(resident,post("/api/residence-requests/register-vehicle"),
            Map.of("licensePlate","30A88888","vehicleType","MOTORBIKE","startDate",future,"reason","Register in advance"))
            .andExpect(status().isCreated());
        long id = latestRequest();
        write(staff,put("/api/residence-requests/"+id+"/review"),Map.of("approved",true,"note","Approved"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        em.flush(); em.clear();
        mvc.perform(get("/api/my-vehicles").session(resident)).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].startDate").value(future));
    }
    @Test void vehicleReadsUseHouseholdOwnershipWithoutDependingOnMemberContacts() throws Exception {
        jdbc.update("update residents set active=0 where household_id=100002"); em.clear();
        mvc.perform(get("/api/my-vehicles").session(resident)).andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(0)).andExpect(jsonPath("$.totalElements").value(0));
        write(resident,post("/api/residence-requests/register-vehicle"),registration("30A88888"))
            .andExpect(status().isConflict());
    }
    Map<String,Object> registration(String plate) {
        return Map.of("licensePlate",plate,"vehicleType","MOTORBIKE","startDate","2026-12-01","reason","Đăng ký gửi xe của hộ");
    }
    long submitRegistration() throws Exception {
        write(resident,post("/api/residence-requests/register-vehicle"),registration("30a-888.88")).andExpect(status().isCreated());
        return latestRequest();
    }
    @Test void registrationRemainsPendingUntilApprovedAndDeliversPrivateResult() throws Exception {
        long id=submitRegistration();
        assertThat(jdbc.queryForObject("select count(*) from vehicles",Integer.class)).isZero();
        mvc.perform(get("/api/residence-requests/mine").session(resident).param("scope","VEHICLE").param("q","30a-888.88"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].status").value("PENDING"));
        mvc.perform(get("/api/residence-requests").session(staff).param("scope","VEHICLE").param("requestType","REGISTER_VEHICLE").param("status","PENDING").param("q","30a-888.88"))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(Long.toString(id))).andExpect(jsonPath("$[0].residentName").value("30A88888"));
        write(staff,put("/api/residence-requests/"+id+"/review"),Map.of("approved",true,"note","Thông tin hợp lệ"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        em.flush(); em.clear();
        mvc.perform(get("/api/my-vehicles").session(resident)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.items[0].licensePlate").value("30A88888"));
        String vehicle=jdbc.queryForObject("select cast(vehicle_id as char) from residence_requests where id=?",String.class,id);
        mvc.perform(get("/api/my-vehicles/"+vehicle).session(resident)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
        mvc.perform(get("/api/my-vehicles/notifications").session(resident)).andExpect(status().isOk()).andExpect(jsonPath("$[0].requestId").value(Long.toString(id))).andExpect(jsonPath("$[0].message").value(org.hamcrest.Matchers.containsString("Thông tin hợp lệ")));
        var other=otherResident();
        mvc.perform(get("/api/my-vehicles/"+vehicle).session(other)).andExpect(status().isNotFound());
        mvc.perform(get("/api/my-vehicles/notifications").session(other)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        write(admin,put("/api/residence-requests/"+id+"/review"),Map.of("approved",true,"note","Duyệt lại")).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select count(*) from request_result_notifications where request_id=?",Integer.class,id)).isEqualTo(1);
    }
    MockHttpSession otherResident() throws Exception {
        jdbc.update("UPDATE users SET password_hash=? WHERE id=100004",encoder.encode("Resident-Test-Only-2026"));
        jdbc.update("INSERT INTO residents(household_id,full_name,birth_date,gender,identity_number,relationship,active,created_at,updated_at) VALUES(100003,'Other vehicle head','1980-01-01','MALE','099999100003','HEAD',TRUE,NOW(6),NOW(6))");
        return login("invoice_other","Resident-Test-Only-2026");
    }
    @Test void stopChangesOfficialRegistrationOnlyAfterApproval() throws Exception {
        String vehicle=create();
        write(resident,post("/api/residence-requests/stop-vehicle"),Map.of("vehicleId",vehicle,"endDate","2026-12-02","reason","Không còn nhu cầu gửi xe")).andExpect(status().isCreated());
        long id=latestRequest();
        mvc.perform(get("/api/my-vehicles/"+vehicle).session(resident)).andExpect(jsonPath("$.status").value("ACTIVE"));
        write(resident,post("/api/residence-requests/stop-vehicle"),Map.of("vehicleId",vehicle,"endDate","2026-12-02","reason","Gửi lại")).andExpect(status().isConflict());
        write(admin,put("/api/residence-requests/"+id+"/review"),Map.of("approved",true,"note","Đồng ý ngừng gửi"))
            .andExpect(status().isOk());
        em.flush(); em.clear();
        mvc.perform(get("/api/my-vehicles/"+vehicle).session(resident)).andExpect(jsonPath("$.status").value("INACTIVE")).andExpect(jsonPath("$.endDate").value("2026-12-02"));
        assertThat(jdbc.queryForObject("select count(*) from request_result_notifications where request_id=?",Integer.class,id)).isEqualTo(1);
    }
    @Test void rejectsWithoutMutatingOfficialDataAndCancellationIsPendingAndOwnerOnly() throws Exception {
        long id=submitRegistration();
        write(admin,put("/api/residence-requests/"+id+"/review"),Map.of("approved",false,"note"," ")).andExpect(status().isBadRequest());
        write(admin,put("/api/residence-requests/"+id+"/review"),Map.of("approved",false,"note","Thiếu điều kiện đăng ký")).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from vehicles",Integer.class)).isZero();
        mvc.perform(get("/api/my-vehicles/notifications").session(resident)).andExpect(jsonPath("$[0].status").value("REJECTED"));
        long pending=submitRegistration();
        write(otherResident(),put("/api/residence-requests/"+pending+"/cancel"),Map.of()).andExpect(status().isConflict());
        write(resident,put("/api/residence-requests/"+pending+"/cancel"),Map.of()).andExpect(status().isOk());
        write(admin,put("/api/residence-requests/"+pending+"/review"),Map.of("approved",true,"note","Đồng ý")).andExpect(status().isConflict());
        write(resident,put("/api/residence-requests/"+id+"/cancel"),Map.of()).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select count(*) from request_result_notifications where request_id=?",Integer.class,pending)).isZero();
    }
    @Test void rechecksPlateAtApprovalAndKeepsRequestPendingOnFailure() throws Exception {
        long id=submitRegistration();
        write(admin,post("/api/vehicles"),body("30A88888")).andExpect(status().isCreated());
        write(staff,put("/api/residence-requests/"+id+"/review"),Map.of("approved",true,"note","Kiểm tra lại")).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select status from residence_requests where id=?",String.class,id)).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("select count(*) from request_result_notifications where request_id=?",Integer.class,id)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from vehicles",Integer.class)).isEqualTo(1);
    }
    @Test void staleStopCannotEndAReplacementRegistration() throws Exception {
        String vehicle=create();
        write(resident,post("/api/residence-requests/stop-vehicle"),Map.of("vehicleId",vehicle,"endDate","2026-12-02","reason","Ngừng gửi")).andExpect(status().isCreated());
        long id=latestRequest();
        write(admin,post("/api/vehicles/"+vehicle+"/stop"),Map.of("endDate","2026-12-02")).andExpect(status().isOk());
        write(admin,post("/api/vehicles/"+vehicle+"/registrations"),Map.of("householdId",100002,"licensePlate","29A12345","vehicleType","MOTORBIKE","startDate","2026-12-03")).andExpect(status().isOk());
        write(staff,put("/api/residence-requests/"+id+"/review"),Map.of("approved",true,"note","Duyệt yêu cầu cũ")).andExpect(status().isConflict());
        em.flush(); em.clear();
        mvc.perform(get("/api/my-vehicles/"+vehicle).session(resident)).andExpect(jsonPath("$.status").value("ACTIVE")).andExpect(jsonPath("$.startDate").value("2026-12-03"));
    }
    @Test void movedOutHouseholdCannotHavePendingRegistrationApproved() throws Exception {
        long id=submitRegistration();
        jdbc.update("update households set move_out_date='2026-12-05' where id=100002"); em.clear();
        write(admin,put("/api/residence-requests/"+id+"/review"),Map.of("approved",true,"note","Duyệt")).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select count(*) from vehicles",Integer.class)).isZero();
    }
    @Test void changedHeadAccountInvalidatesPendingRequest() throws Exception {
        long id=submitRegistration();
        jdbc.update("update households set user_id=100001 where id=100002"); em.clear();
        write(admin,put("/api/residence-requests/"+id+"/review"),Map.of("approved",true,"note","Duyệt")).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select status from residence_requests where id=?",String.class,id)).isEqualTo("PENDING");
    }
    @Test void validatesSubmissionAndForbidsOfficialWritesAndCrossHouseholdTargets() throws Exception {
        submitRegistration();
        write(resident,post("/api/residence-requests/register-vehicle"),registration("30A 88888")).andExpect(status().isConflict());
        write(resident,post("/api/residence-requests/register-vehicle"),Map.of("licensePlate","ABC","vehicleType","BICYCLE","startDate","2026-12-01","reason","Test")).andExpect(status().isBadRequest());
        write(resident,post("/api/residence-requests/register-vehicle"),Map.of("licensePlate","ABC","vehicleType","CAR","startDate","2026-12-01","reason","Test","householdId",100003)).andExpect(status().isBadRequest());
        write(resident,post("/api/vehicles"),body("30A12345")).andExpect(status().isForbidden());
        write(admin,post("/api/residence-requests/register-vehicle"),registration("30A12345")).andExpect(status().isNotFound());
        var response=mapper.readTree(write(admin,post("/api/vehicles"),Map.of("householdId",100003,"licensePlate","30A12345","vehicleType","CAR","startDate","2026-12-01")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        write(resident,post("/api/residence-requests/stop-vehicle"),Map.of("vehicleId",response.get("id").asText(),"endDate","2026-12-02","reason","Test")).andExpect(status().isNotFound());
        mvc.perform(get("/api/residence-requests/statistics").session(resident).param("scope","VEHICLE")).andExpect(status().isForbidden());
        mvc.perform(get("/api/my-vehicles").session(admin)).andExpect(status().isForbidden());
    }

}
