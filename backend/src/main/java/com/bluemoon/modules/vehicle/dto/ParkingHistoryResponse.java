package com.bluemoon.modules.vehicle.dto;
import com.bluemoon.modules.vehicle.entity.*;
import java.time.LocalDate;
public record ParkingHistoryResponse(String id, String householdId, String apartmentCode, String licensePlate,
    VehicleType vehicleType, ParkingStatus status, LocalDate startDate, LocalDate endDate) {}
