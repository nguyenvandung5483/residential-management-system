package com.bluemoon.modules.vehicle.dto;
import com.bluemoon.modules.vehicle.entity.VehicleType;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
public record VehicleRequest(@NotNull @Positive Long householdId, @NotBlank @Size(max=40) String licensePlate,
    @NotNull VehicleType vehicleType, @NotNull LocalDate startDate) {}
