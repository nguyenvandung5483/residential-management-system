package com.bluemoon;

import com.bluemoon.modules.vehicle.service.VehicleService;
import com.bluemoon.modules.vehicle.dto.VehicleRequest;
import com.bluemoon.modules.vehicle.entity.VehicleType;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import com.bluemoon.common.exception.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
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
class VehicleManagementIntegrationTest {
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
    @Test void managementCanCreateSearchFilterEditStopAndSeeHouseholdVehicles() throws Exception {
        String id = create();
        for (String query : new String[]{"29a-123.45", "INV-01", "Nguyen Vehicle Head"}) {
            mvc.perform(get("/api/vehicles").session(admin).param("q",query).param("type","MOTORBIKE").param("status","ACTIVE"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].headName").value("Nguyen Vehicle Head"));
        }
        mvc.perform(get("/api/vehicles").session(staff).param("householdId","100002")).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(id));
        mvc.perform(get("/api/vehicles").session(admin).param("type","CAR")).andExpect(jsonPath("$.totalElements").value(0));
        write(admin, put("/api/vehicles/"+id), Map.of("householdId",100002,"licensePlate","30a-999.99","vehicleType","CAR","startDate","2026-12-02"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.licensePlate").value("30A99999")).andExpect(jsonPath("$.vehicleType").value("CAR"));
        em.flush(); em.clear();
        mvc.perform(get("/api/vehicles/"+id).session(staff)).andExpect(status().isOk()).andExpect(jsonPath("$.startDate").value("2026-12-02"));
        write(staff, post("/api/vehicles/"+id+"/stop"), Map.of("endDate","2026-12-03"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INACTIVE"));
        mvc.perform(get("/api/vehicles").session(admin).param("status","ACTIVE")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/vehicles/"+id+"/history").session(admin))
            .andExpect(jsonPath("$[0].licensePlate").value("30A99999")).andExpect(jsonPath("$[0].endDate").value("2026-12-03"));
        write(admin, post("/api/vehicles/"+id+"/stop"),Map.of("endDate","2026-12-04")).andExpect(status().isConflict());
    }
    @Test void reregistrationPreservesHistoryAndCannotTransferToAnotherHousehold() throws Exception {
        String id = create();
        write(admin, post("/api/vehicles/"+id+"/stop"),Map.of("endDate","2026-12-02")).andExpect(status().isOk());
        write(staff, post("/api/vehicles/"+id+"/registrations"),Map.of("householdId",100003,"licensePlate","30A88888","vehicleType","CAR","startDate","2026-12-03"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VEHICLE_HOUSEHOLD_IMMUTABLE"));
        write(staff, post("/api/vehicles/"+id+"/registrations"),Map.of("householdId",100002,"licensePlate","30A88888","vehicleType","CAR","startDate","2026-12-03"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.householdId").value("100002"));
        em.flush(); em.clear();
        mvc.perform(get("/api/vehicles/"+id+"/history").session(admin)).andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[1].licensePlate").value("29A12345"))
            .andExpect(jsonPath("$[1].householdId").value("100002"));
        write(admin, put("/api/vehicles/"+id), Map.of("householdId",100002,"licensePlate","30A88888","vehicleType","CAR","startDate","2026-12-02"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.startDate").exists());
    }
    @Test void duplicateCanonicalPlateAndInvalidLifecycleAreRejected() throws Exception {
        String id = create();
        write(admin, post("/api/vehicles"), body("29A 12345")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VEHICLE_PLATE_ACTIVE"));
        write(admin, post("/api/vehicles/"+id+"/stop"),Map.of("endDate","2026-11-30")).andExpect(status().isBadRequest());
        write(admin, post("/api/vehicles"),Map.of("householdId",100001,"licensePlate","30A12345","vehicleType","CAR","startDate","2026-12-01"))
            .andExpect(status().isBadRequest());
        write(admin, post("/api/vehicles"),Map.of("householdId",100002,"licensePlate","30A12345","vehicleType","BICYCLE","startDate","2026-12-01"))
            .andExpect(status().isBadRequest());
        write(admin, post("/api/vehicles"),Map.of("householdId",100002,"licensePlate","30A12345","vehicleType","CAR","startDate","2000-01-01"))
            .andExpect(status().isBadRequest());
        for (var param : Map.of("size","101","page","-1","type","BICYCLE","status","BAD").entrySet())
            mvc.perform(get("/api/vehicles").session(admin).param(param.getKey(),param.getValue())).andExpect(status().isBadRequest());
    }
    @Test void managementCanCreateAndEditFutureRegistration() throws Exception {
        String future = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(10).toString();
        String id = mapper.readTree(write(staff, post("/api/vehicles"),
            Map.of("householdId",100002,"licensePlate","30A12345","vehicleType","CAR","startDate",future))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.startDate").value(future))
            .andReturn().getResponse().getContentAsString()).get("id").asText();
        String later = LocalDate.parse(future).plusDays(1).toString();
        write(admin, put("/api/vehicles/"+id),
            Map.of("householdId",100002,"licensePlate","30A12345","vehicleType","CAR","startDate",later))
            .andExpect(status().isOk()).andExpect(jsonPath("$.startDate").value(later));
    }
    @Test void residentAndAnonymousCannotAccessManagementAndNoDeleteEndpointExists() throws Exception {
        String id = create();
        for (String path : new String[]{"/api/vehicles","/api/vehicles/"+id,"/api/vehicles/"+id+"/history"}) {
            mvc.perform(get(path).session(resident)).andExpect(status().isForbidden());
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
        write(resident,post("/api/vehicles"),body("30A12345")).andExpect(status().isForbidden());
        write(resident,put("/api/vehicles/"+id),body("30A12345")).andExpect(status().isForbidden());
        write(resident,post("/api/vehicles/"+id+"/stop"),Map.of("endDate","2026-12-02")).andExpect(status().isForbidden());
        write(admin,delete("/api/vehicles/"+id),Map.of()).andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/api/vehicles").session(admin).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body("30A12345"))))
            .andExpect(status().isForbidden());
    }
    @Test void revokedActorCannotWriteThroughService() {
        var actor = SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        jdbc.update("UPDATE users SET auth_version=auth_version+1 WHERE id=?",actor.id()); em.clear();
        assertThatThrownBy(() -> service.create(actor,new VehicleRequest(100002L,"30A12345",VehicleType.CAR,LocalDate.of(2026,12,1))))
            .isInstanceOfSatisfying(BusinessException.class,e -> assertThat(e.status().value()).isEqualTo(401));
    }
}
