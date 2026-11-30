package com.bluemoon.modules.household;

import jakarta.validation.constraints.*;
import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonAnySetter;

public record ResidentRequest(
 @NotBlank @Size(max=120) String fullName,
 @NotNull @PastOrPresent LocalDate birthDate,
 @NotNull @Pattern(regexp="MALE|FEMALE|OTHER") String gender,
 @NotBlank @Size(max=60) String relationship,
 @Pattern(regexp="\\+?[0-9]{7,15}") String phone,
 @Size(max=32) String identityNumber) {
 public ResidentRequest {
  fullName=fullName==null?null:fullName.strip();
  relationship=relationship==null?null:relationship.strip();
  phone=phone==null||phone.isBlank()?null:phone.strip();
  identityNumber=identityNumber==null||identityNumber.isBlank()?null:identityNumber.strip();
 }
 @JsonAnySetter public void reject(String key,Object value) { throw new IllegalArgumentException("Unsupported resident field"); }
}
