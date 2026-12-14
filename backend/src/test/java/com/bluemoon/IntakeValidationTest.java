package com.bluemoon;

import com.bluemoon.modules.household.dto.CreateHouseholdRequest;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.resident.service.ResidentValidator;
import jakarta.validation.Validation;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class IntakeValidationTest {
    @Test void validatesMemberIdentityAndOptionalPhone() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            for (String identity : new String[]{"", "123", "01234567890A"}) {
                assertFalse(validator.validate(new CreateHouseholdRequest.MemberInput(
                    "Member", LocalDate.of(2010, 1, 1), Gender.MALE, "Con", identity, null)).isEmpty());
            }
            assertTrue(validator.validate(new CreateHouseholdRequest.MemberInput(
                "Member", LocalDate.of(2010, 1, 1), Gender.MALE, "Con", "012345678901", null)).isEmpty());
        }
    }
    @Test void rejectsHistoricalIdentityAndSecondHead() {
        var repository = mock(ResidentRepository.class);
        var validator = new ResidentValidator(repository);
        when(repository.existsByIdentityNumber("012345678901")).thenReturn(true);
        assertThrows(RuntimeException.class, () -> validator.validateForActiveHousehold(
            LocalDate.of(2010, 1, 1), Gender.MALE, "Con", false, "012345678901", null, "members[0]."));
        assertThrows(RuntimeException.class, () -> validator.validateForActiveHousehold(
            LocalDate.of(2010, 1, 1), Gender.MALE, "HEAD", false, "012345678902", null, "members[0]."));
    }
}
