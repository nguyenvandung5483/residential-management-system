package com.bluemoon;

import com.bluemoon.modules.fee.dto.CreateFeeTypeRequest;
import com.bluemoon.modules.fee.service.FeeTypeService;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
@Transactional
class FeeTypeIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired FeeTypeService service;
    @Autowired UserRepository users;
    MockHttpSession admin, staff, resident;

    @BeforeEach void setup() throws Exception {
        jdbc.update("delete from fee_types where code in ('PARKING_MOTORBIKE','PARKING_CAR','ELECTRICITY','WATER','INTERNET','MAINTENANCE','EXTRA_FEE')");
        assertThat(jdbc.queryForObject("select count(*) from fee_types", Integer.class)).as("Use an isolated fee test schema").isZero();
        admin = login("test_admin", "Admin-Test-Only-2026");
        staff = login("test_staff", "Staff-Test-Only-2026");
        String username = "fee_res_" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("insert into users(username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values(?,?,'Fee Resident','RESIDENT',true,0,now(6),now(6))",
                username, encoder.encode("Resident-Test-Only-2026"));
        resident = login(username, "Resident-Test-Only-2026");
    }

    MockHttpSession login(String username, String password) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession();
        var token = mapper.readTree(result.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session).header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk());
        return session;
    }
    ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        var token = mapper.readTree(result.getResponse().getContentAsString());
        return mvc.perform(request.session(session).header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)));
    }
    String create(MockHttpSession session, String code, String name) throws Exception {
        var result = write(session, post("/api/fee-types"), Map.of("code", code, "name", name))
                .andExpect(status().isCreated()).andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.calculationMethod").value("BY_AREA"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.unitPrice").doesNotExist()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    @Test void editsAndClearsDefaultPriceWithExactDecimals() throws Exception {
        String id = create(admin, "SERVICE", "Phí dịch vụ");
        write(staff, put("/api/fee-types/" + id), Map.of("name", "Phí dịch vụ", "defaultUnitPrice", "5000.50"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.defaultUnitPrice").value("5000.50"));
        mvc.perform(get("/api/fee-types/" + id).session(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultUnitPrice").value("5000.50"));
        for (String price : List.of("0", "-1", "1.001", "10000000000000")) {
            write(admin, put("/api/fee-types/" + id), Map.of("name", "Phí dịch vụ", "defaultUnitPrice", price))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.defaultUnitPrice").exists());
        }
        var clear = new HashMap<String,Object>(); clear.put("name", "Phí dịch vụ"); clear.put("defaultUnitPrice", null);
        write(admin, put("/api/fee-types/" + id), clear).andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultUnitPrice").isEmpty());
    }

    @Test void managementCanCreateEditDeactivateAndReactivateWithoutChangingIdentity() throws Exception {
        String id = create(admin, " service ", " Phí dịch vụ ");
        mvc.perform(get("/api/fee-types/" + id).session(staff)).andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SERVICE")).andExpect(jsonPath("$.name").value("Phí dịch vụ"));
        write(staff, put("/api/fee-types/" + id), Map.of("name", "Dịch vụ chung cư", "description", "Theo diện tích mỗi tháng"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id)).andExpect(jsonPath("$.code").value("SERVICE"));
        write(staff, patch("/api/fee-types/" + id + "/status"), Map.of("active", false))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        write(admin, post("/api/fee-types"), Map.of("code", "SERVICE", "name", "New service"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.fieldErrors.code").exists());
        write(admin, patch("/api/fee-types/" + id + "/status"), Map.of("active", true))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true));
        create(staff, "MANAGEMENT", "Phí quản lý");
        assertThat(jdbc.queryForObject("select count(*) from fee_types", Integer.class)).isEqualTo(2);
        // No delete API, even for a fee with no financial references yet.
        write(admin, delete("/api/fee-types/" + id), Map.of()).andExpect(status().isMethodNotAllowed());
        assertThat(jdbc.queryForObject("select count(*) from fee_types where id=?", Integer.class, id)).isEqualTo(1);
    }

    @Test void duplicateNamesUseDatabaseCollationAndStatusDoesNotReleaseUniqueness() throws Exception {
        String first = create(admin, "SERVICE", "Phí chung cư");
        write(staff, post("/api/fee-types"), Map.of("code", "MANAGEMENT", "name", " PHÍ CHUNG CƯ "))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.fieldErrors.name").exists());
        String second = create(staff, "MANAGEMENT", "Phí quản lý");
        write(admin, put("/api/fee-types/" + second), Map.of("name", "phí chung cư"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FEE_TYPE_NAME_TAKEN"));
        write(admin, put("/api/fee-types/" + first), Map.of("name", "Phí chung cư", "description", "   "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.description").isEmpty());
        assertThat(jdbc.queryForObject("select name from fee_types where id=?", String.class, second)).isEqualTo("Phí quản lý");
    }

    @Test void searchFiltersPaginationAndLiteralWildcards() throws Exception {
        String first = create(admin, "SERVICE", "Phí dịch vụ");
        create(staff, "MANAGEMENT", "Phí quản lý");
        write(admin, put("/api/fee-types/" + first), Map.of("name", "Phí dịch vụ", "description", "Diện tích m²/tháng"))
                .andExpect(status().isOk());
        write(staff, patch("/api/fee-types/" + first + "/status"), Map.of("active", false)).andExpect(status().isOk());
        mvc.perform(get("/api/fee-types").session(staff).param("size", "1").param("page", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items[0].code").value("SERVICE"));
        mvc.perform(get("/api/fee-types").session(admin).param("code", "SERVICE").param("active", "false").param("q", "m²/tháng"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/fee-types").session(staff).param("active", "true").param("sort", "name,desc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].code").value("MANAGEMENT"));
        for (String q : List.of("%", "_", "!", "missing"))
            mvc.perform(get("/api/fee-types").session(admin).param("q", q)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @ParameterizedTest @ValueSource(strings = {"PARKING", "ELECTRICITY", "WATER", "OTHER", "", "1"})
    void rejectsCodesOutsideV1(String code) throws Exception {
        write(admin, post("/api/fee-types"), Map.of("code", code, "name", "Unsupported"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.code").exists());
        assertThat(jdbc.queryForObject("select count(*) from fee_types", Integer.class)).isZero();
    }

    @Test void validatesLengthsBlankRequiredFieldsAndReadParameters() throws Exception {
        for (var body : List.of(Map.of("code", "SERVICE", "name", " "), Map.of("code", "SERVICE", "name", "x".repeat(121)),
                Map.of("code", "SERVICE", "name", "A", "description", "x".repeat(501)), Map.of("name", "No code")))
            write(admin, post("/api/fee-types"), body).andExpect(status().isBadRequest());
        for (var query : List.of(Map.of("size", "101"), Map.of("size", "0"), Map.of("page", "-1"), Map.of("active", "ACTIVE"),
                Map.of("code", "PARKING"), Map.of("q", "x".repeat(121)), Map.of("sort", "unitPrice,asc"), Map.of("sort", "id,invalid"))) {
            var request = get("/api/fee-types").session(staff); query.forEach(request::param);
            mvc.perform(request).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/fee-types/999999999").session(admin)).andExpect(status().isNotFound());
        write(staff, put("/api/fee-types/999999999"), Map.of("name", "Missing")).andExpect(status().isNotFound());
        write(staff, patch("/api/fee-types/999999999/status"), Map.of("active", true)).andExpect(status().isNotFound());
    }

    @Test void rejectsPriceMethodCodeChangesAndUnknownFields() throws Exception {
        for (String field : List.of("unitPrice", "price", "calculationMethod", "active", "id")) {
            var body = new HashMap<String, Object>(Map.of("code", "SERVICE", "name", "Phí dịch vụ"));
            body.put(field, "unsupported");
            write(admin, post("/api/fee-types"), body).andExpect(status().isBadRequest());
        }
        String id = create(admin, "SERVICE", "Phí dịch vụ");
        write(admin, put("/api/fee-types/" + id), Map.of("name", "Updated", "code", "MANAGEMENT")).andExpect(status().isBadRequest());
        write(admin, patch("/api/fee-types/" + id + "/status"), Map.of()).andExpect(status().isBadRequest());
        write(admin, patch("/api/fee-types/" + id + "/status"), Map.of("active", false, "name", "Unknown")).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select active from fee_types where id=?", Boolean.class, id)).isTrue();
    }

    @Test void rejectsResidentsGuestsCsrfAndRevokedActors() throws Exception {
        String id = create(admin, "SERVICE", "Phí dịch vụ");
        for (String path : List.of("/api/fee-types", "/api/fee-types/" + id)) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).session(resident)).andExpect(status().isForbidden());
        }
        write(resident, post("/api/fee-types"), Map.of("code", "MANAGEMENT", "name", "Forbidden")).andExpect(status().isForbidden());
        write(resident, put("/api/fee-types/" + id), Map.of("name", "Forbidden")).andExpect(status().isForbidden());
        write(resident, patch("/api/fee-types/" + id + "/status"), Map.of("active", false)).andExpect(status().isForbidden());
        write(resident, delete("/api/fee-types/" + id), Map.of()).andExpect(status().isForbidden());
        mvc.perform(post("/api/fee-types").session(admin).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        var account = users.findByUsername("test_staff").orElseThrow();
        var stale = new SessionUser(account.getId(), account.getUsername(), account.getFullName(), Role.STAFF, account.getAuthVersion() + 1);
        assertThatThrownBy(() -> service.create(stale, new CreateFeeTypeRequest("MANAGEMENT", "Forbidden", null)))
                .hasMessageContaining("Thông tin đăng nhập đã thay đổi");
        assertThat(jdbc.queryForObject("select count(*) from fee_types", Integer.class)).isEqualTo(1);
    }
}
