package com.bluemoon.modules.invoice.dto;
import java.time.LocalDate;
/** Immutable evidence copied from parking history at issuance. */
public record VehicleChargeSnapshot(Long vehicleId, Long registrationId, String licensePlate, String vehicleType,
                                    LocalDate startDate, LocalDate endDate) {}
