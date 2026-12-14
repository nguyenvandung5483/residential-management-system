package com.bluemoon;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.household.entity.*;
import com.bluemoon.modules.household.repository.*;
import com.bluemoon.modules.household.service.*;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.resident.service.*;
import com.bluemoon.modules.user.repository.UserRepository;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ResidentResidenceStatusTest {
    @Test void resolvesFourStatusesAndPrioritizesAbsenceThenMoveOut() {
        var residents = mock(ResidentRepository.class);
        var registrations = mock(ResidenceRegistrationRepository.class);
        var service = new ResidentService(residents, mock(HouseholdRepository.class),
                mock(ResidentValidator.class), mock(UserRepository.class), mock(ResidenceEventService.class),
                mock(ResidenceRegistrationService.class), registrations);
        var resident = mock(Resident.class);
        var household = mock(Household.class);
        var apartment = mock(Apartment.class);
        when(resident.getId()).thenReturn(1L);
        when(resident.isActive()).thenReturn(true);
        when(resident.getHousehold()).thenReturn(household);
        when(household.getId()).thenReturn(2L);
        when(household.getApartment()).thenReturn(apartment);
        when(apartment.getId()).thenReturn(3L);
        when(residents.findByIdWithHousehold(1L)).thenReturn(Optional.of(resident));
        when(registrations.findEffectiveForResidents(anyCollection(), any())).thenReturn(List.of());
        assertThat(service.get(1L).residenceStatus()).isEqualTo("PERMANENT_RESIDENCE");

        var temporary = new ResidenceRegistration(resident, household, RegistrationType.TEMPORARY_RESIDENCE,
                LocalDate.of(2026, 1, 1), null, null, "Test", null);
        var absence = new ResidenceRegistration(resident, household, RegistrationType.TEMPORARY_ABSENCE,
                LocalDate.of(2026, 1, 1), null, null, "Test", null);
        when(registrations.findEffectiveForResidents(anyCollection(), any())).thenReturn(List.of(temporary));
        assertThat(service.get(1L).residenceStatus()).isEqualTo("TEMPORARY_RESIDENCE");
        when(registrations.findEffectiveForResidents(anyCollection(), any())).thenReturn(List.of(temporary, absence));
        assertThat(service.get(1L).residenceStatus()).isEqualTo("TEMPORARY_ABSENCE");
        when(resident.isActive()).thenReturn(false);
        assertThat(service.get(1L).residenceStatus()).isEqualTo("MOVED_OUT");
    }
}
