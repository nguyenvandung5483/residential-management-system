package com.bluemoon;

import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.vehicle.entity.*;
import com.bluemoon.modules.vehicle.repository.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.*;
import org.springframework.test.context.*;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles({"dev", "test"})
@ContextConfiguration(initializers = TestDatabaseGuard.class)
@Transactional
class VehicleRepositoryIntegrationTest {
    @Autowired VehicleRepository vehicles;
    @Autowired ParkingRegistrationRepository registrations;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;
    @BeforeEach void seed() {
        jdbc.execute((ConnectionCallback<Void>) c -> { InvoiceTestFixtures.seed(c); return null; });
    }
    Vehicle vehicle(String plate, long household) {
        return vehicles.save(new Vehicle(em.getReference(Household.class, household), plate, VehicleType.CAR));
    }
    @Test void retainsHistoryAndAllowsPlateReuseAfterEnding() {
        var vehicle = vehicle("29a-123.45", 100002L);
        var first = registrations.save(new ParkingRegistration(vehicle, LocalDate.of(2026, 12, 1)));
        em.flush();
        assertThat(registrations.existsActiveByLicensePlate("29A 12345")).isTrue();
        first.end(LocalDate.of(2026, 12, 2));
        em.flush();
        var nextVehicle = vehicle("29A12345", 100003L);
        var next = registrations.save(new ParkingRegistration(nextVehicle, LocalDate.of(2026, 12, 3)));
        em.flush(); em.clear();
        assertThat(registrations.findById(first.getId()).orElseThrow().getStatus()).isEqualTo(ParkingStatus.INACTIVE);
        assertThat(registrations.findByVehicleHouseholdIdOrderByStartDateDescIdDesc(100002L)).hasSize(1);
        assertThat(registrations.findById(next.getId()).orElseThrow().getVehicle().getHousehold().getId()).isEqualTo(100003L);
    }
    @Test void databaseRejectsDuplicateActivePlateAcrossHouseholds() {
        registrations.save(new ParkingRegistration(vehicle("29a-123.45", 100002L), LocalDate.of(2026, 12, 1)));
        em.flush();
        assertThatThrownBy(() -> {
            registrations.save(new ParkingRegistration(vehicle("29A12345", 100003L), LocalDate.of(2026, 12, 2)));
            em.flush();
        }).isInstanceOf(RuntimeException.class);
    }
    @Test void databaseEnforcesTypesCanonicalPlateDatesAndForeignKeys() {
        var v = vehicle("30A12345", 100002L); em.flush();
        assertThatThrownBy(() -> jdbc.update("INSERT INTO vehicles(household_id,license_plate,vehicle_type) VALUES(100002,'30a-123','CAR')"))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO vehicles(household_id,license_plate,vehicle_type) VALUES(100002,'30A123','BICYCLE')"))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO parking_registrations(vehicle_id,license_plate,household_id,vehicle_type,start_date,end_date,status) VALUES(?,?,100002,'CAR','2026-12-02','2026-12-01','INACTIVE')", v.getId(), v.getLicensePlate()))
                .hasMessageContaining("ck_parking_dates");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO parking_registrations(vehicle_id,license_plate,household_id,vehicle_type,start_date,status) VALUES(-1,'OTHER',100002,'CAR','2026-12-02','ACTIVE')"))
                .hasMessageContaining("fk_parking_vehicle_identity");
        registrations.save(new ParkingRegistration(v, LocalDate.of(2026,12,1))); em.flush();
        assertThatThrownBy(() -> jdbc.update("DELETE FROM vehicles WHERE id=?",v.getId()))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }
}
