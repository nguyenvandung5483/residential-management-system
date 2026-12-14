package com.bluemoon;

import com.bluemoon.common.exception.ApiExceptionHandler;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.household.controller.HouseholdIntakeController;
import com.bluemoon.modules.household.dto.CreateHouseholdRequest;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.household.service.HouseholdService;
import com.bluemoon.modules.household.service.ResidenceEventService;
import com.bluemoon.modules.household.service.ResidenceRegistrationService;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.resident.service.ResidentValidator;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.AdminWriteGuard;
import jakarta.validation.Validation;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class IntakeStepValidationTest {
    private static final String PAYLOAD = """
        {"apartmentId":1,"moveInDate":"2026-12-02","note":null,
         "representative":{"fullName":"Owner","birthDate":"1999-01-01","gender":"MALE","phone":null,"identityNumber":"038199000000","note":null},
         "account":{"username":"house101","password":"InitialPassword","email":null},
         "members":[{"fullName":"Member","birthDate":"2002-03-03","gender":"FEMALE","relationship":"Vợ","identityNumber":"038206000001","phone":null}]}
        """;

    @Test void stepValidationDecodesActualPayloadAndNeverCreatesHousehold() throws Exception {
        var service = mock(HouseholdService.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var mvc = MockMvcBuilders.standaloneSetup(new HouseholdIntakeController(service, factory.getValidator()))
                    .setControllerAdvice(new ApiExceptionHandler())
                    .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver()).build();
            mvc.perform(post("/api/household-intake/validate?step=0").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"apartmentId\":1,\"moveInDate\":\"2026-12-02\"}"))
                    .andExpect(status().isNoContent());
            mvc.perform(post("/api/household-intake/validate?step=2").contentType(MediaType.APPLICATION_JSON).content(PAYLOAD))
                    .andExpect(status().isNoContent());
            verify(service, never()).create(any(), any());
            verify(service).validateIntakeStep(isNull(), any(), eq(2));
        }
    }

    @Test void invalidMemberIsReturnedAtItsExactFieldAndPreventsAdvancement() throws Exception {
        var service = mock(HouseholdService.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var mvc = MockMvcBuilders.standaloneSetup(new HouseholdIntakeController(service, factory.getValidator()))
                    .setControllerAdvice(new ApiExceptionHandler())
                    .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver()).build();
            mvc.perform(post("/api/household-intake/validate?step=2").contentType(MediaType.APPLICATION_JSON)
                    .content(PAYLOAD.replace("038206000001", "bad")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors['members[0].identityNumber']").exists());
            verifyNoInteractions(service);
        }
    }

    @Test void invalidJsonValuePointsToItsFieldWithoutEchoingPersonalData() throws Exception {
        var service = mock(HouseholdService.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var mvc = MockMvcBuilders.standaloneSetup(new HouseholdIntakeController(service, factory.getValidator()))
                    .setControllerAdvice(new ApiExceptionHandler())
                    .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver()).build();
            mvc.perform(post("/api/household-intake/validate?step=2").contentType(MediaType.APPLICATION_JSON)
                    .content(PAYLOAD.replace("2002-03-03", "invalid-date")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors['members[0].birthDate']").exists());
            verifyNoInteractions(service);
        }
    }

    @Test void preflightChecksOccupiedApartmentUsernameAndHistoricalMemberIdentityWithoutWrites() {
        var households = mock(HouseholdRepository.class);
        var residents = mock(ResidentRepository.class);
        var apartments = mock(ApartmentRepository.class);
        var users = mock(UserRepository.class);
        var service = new HouseholdService(households, residents, apartments, mock(ResidentValidator.class),
                mock(AdminWriteGuard.class), users, mock(PasswordEncoder.class), mock(ResidenceEventService.class),
                mock(ResidenceRegistrationService.class), mock(com.bluemoon.modules.vehicle.service.VehicleHouseholdLifecycle.class));
        when(apartments.existsById(1L)).thenReturn(true);
        when(households.existsActiveByApartmentId(1L)).thenReturn(true);
        when(users.existsByUsername("house101")).thenReturn(true);
        when(residents.existsByIdentityNumber("038206000001")).thenReturn(true);
        var body = new CreateHouseholdRequest(1L, LocalDate.of(2026, 12, 2), null,
                new CreateHouseholdRequest.RepresentativeInput("Owner", LocalDate.of(1999, 1, 1), Gender.MALE, null, "038199000000", null),
                new CreateHouseholdRequest.AccountInput("house101", "InitialPassword", null),
                List.of(new CreateHouseholdRequest.MemberInput("Member", LocalDate.of(2002, 3, 3), Gender.FEMALE, "Vợ", "038206000001", null)));
        var error = assertThrows(BusinessException.class, () -> service.validateIntakeStep(null, body, 2));
        assertEquals(3, error.fields().size());
        assertTrue(error.fields().containsKey("apartmentId"));
        assertTrue(error.fields().containsKey("account.username"));
        assertTrue(error.fields().containsKey("members[0].identityNumber"));
        verify(households, never()).saveAndFlush(any());
        verify(residents, never()).saveAndFlush(any());
        verify(users, never()).saveAndFlush(any());
    }
}
