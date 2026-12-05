package com.bluemoon.modules.donation.dto;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
public record CampaignRequest(@NotBlank @Size(max=150) String name,@NotBlank @Size(max=500) String purpose,@NotNull LocalDate startsOn,@NotNull LocalDate endsOn) {}
