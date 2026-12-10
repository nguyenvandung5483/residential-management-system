package com.bluemoon;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.fee.dto.CreateFeeTypeRequest;
import com.bluemoon.modules.fee.service.FeeTypeService;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
class FeeTypeConcurrencyTest {
    @Autowired FeeTypeService service;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    String prefix;

    @BeforeEach void setup() {
        assertThat(jdbc.queryForObject("select count(*) from fee_types where code in ('SERVICE','MANAGEMENT')", Integer.class)).isZero();
        prefix = "FeeRace_" + UUID.randomUUID();
    }
    @AfterEach void cleanup() {
        if (prefix != null) jdbc.update("delete from fee_types where left(name,?)=?", prefix.length(), prefix);
    }
    @Test void simultaneousSameCodeCreatesOnlyOneRecord() throws Exception { race("SERVICE", "SERVICE", prefix + "A", prefix + "B"); }
    @Test void simultaneousSameNameCreatesOnlyOneRecord() throws Exception { race("SERVICE", "MANAGEMENT", prefix, prefix); }

    void race(String firstCode, String secondCode, String firstName, String secondName) throws Exception {
        var admin = SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        var staff = SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        var ready = new CountDownLatch(2); var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var one = pool.submit(() -> create(admin, firstCode, firstName, ready, start));
            var two = pool.submit(() -> create(staff, secondCode, secondName, ready, start));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue(); start.countDown();
            assertThat(List.of(one.get(20, TimeUnit.SECONDS), two.get(20, TimeUnit.SECONDS))).containsExactlyInAnyOrder(201, 409);
            assertThat(jdbc.queryForObject("select count(*) from fee_types where code in ('SERVICE','MANAGEMENT')", Integer.class)).isEqualTo(1);
        } finally { start.countDown(); pool.shutdownNow(); pool.awaitTermination(10, TimeUnit.SECONDS); }
    }
    int create(SessionUser actor, String code, String name, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown(); start.await();
        try { service.create(actor, new CreateFeeTypeRequest(code, name, null)); return 201; }
        catch (BusinessException e) { return e.status().value(); }
        catch (DataIntegrityViolationException e) { return 409; }
    }
}
