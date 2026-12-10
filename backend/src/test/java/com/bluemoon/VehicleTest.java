package com.bluemoon;

import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.vehicle.entity.*;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.assertj.core.api.Assertions.*;

class VehicleTest {
    @Test void normalizesFormattingAndRejectsUnsupportedCharacters() {
        assertThat(LicensePlate.normalize(" 29a-123.45 ")).isEqualTo("29A12345");
        assertThatThrownBy(() -> LicensePlate.normalize(null)).isInstanceOf(IllegalArgumentException.class);
        for (String value : new String[]{"", " - . ", "29A/123", "Đ123", "A".repeat(21)})
            assertThatThrownBy(() -> LicensePlate.normalize(value)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void endingPreservesIdentityAndCannotRewriteCompletedHistory() {
        // Entity reference only; no database access is needed for lifecycle validation.
        Household household = org.mockito.Mockito.mock(Household.class);
        Vehicle vehicle = new Vehicle(household, "29a-123.45", VehicleType.MOTORBIKE);
        LocalDate start = LocalDate.of(2026, 12, 1);
        ParkingRegistration registration = new ParkingRegistration(vehicle, start);
        assertThatThrownBy(() -> registration.end(start.minusDays(1))).isInstanceOf(IllegalArgumentException.class);
        assertThat(registration.getStatus()).isEqualTo(ParkingStatus.ACTIVE);
        registration.end(start);
        assertThat(registration.getStatus()).isEqualTo(ParkingStatus.INACTIVE);
        assertThat(registration.getEndDate()).isEqualTo(start);
        assertThat(registration.getLicensePlate()).isEqualTo("29A12345");
        assertThat(registration.getVehicle().getHousehold()).isSameAs(household);
        assertThatThrownBy(() -> registration.end(start.plusDays(1))).isInstanceOf(IllegalStateException.class);
    }
}
