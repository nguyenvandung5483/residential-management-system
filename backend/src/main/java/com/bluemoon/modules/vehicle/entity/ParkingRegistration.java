package com.bluemoon.modules.vehicle.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "parking_registrations")
public class ParkingRegistration {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false, updatable = false)
    private Vehicle vehicle;
    @Column(name = "license_plate", nullable = false, length = 20)
    private String licensePlate;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id", nullable = false)
    private com.bluemoon.modules.household.entity.Household household;
    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false, length = 20)
    private VehicleType vehicleType;
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;
    @Column(name = "end_date")
    private LocalDate endDate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ParkingStatus status;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    protected ParkingRegistration() {}
    public ParkingRegistration(Vehicle vehicle, LocalDate startDate) {
        this.vehicle = Objects.requireNonNull(vehicle);
        this.licensePlate = vehicle.getLicensePlate();
        this.household = vehicle.getHousehold();
        this.vehicleType = vehicle.getVehicleType();
        this.startDate = Objects.requireNonNull(startDate);
        this.status = ParkingStatus.ACTIVE;
    }
    public void end(LocalDate date) {
        if (status != ParkingStatus.ACTIVE) throw new IllegalStateException("Registration has already ended");
        if (Objects.requireNonNull(date).isBefore(startDate))
            throw new IllegalArgumentException("End date must not precede start date");
        endDate = date;
        status = ParkingStatus.INACTIVE;
    }
    @PrePersist void prePersist() { createdAt = updatedAt = Instant.now(); }
    @PreUpdate void preUpdate() { updatedAt = Instant.now(); }
    public Long getId() { return id; }
    public com.bluemoon.modules.household.entity.Household getHousehold() { return household; }
    public VehicleType getVehicleType() { return vehicleType; }
    public void updateActive(LocalDate start) {
        if (status != ParkingStatus.ACTIVE) throw new IllegalStateException("Registration has already ended");
        startDate = Objects.requireNonNull(start);
        licensePlate = vehicle.getLicensePlate();
        household = vehicle.getHousehold();
        vehicleType = vehicle.getVehicleType();
    }
    public Vehicle getVehicle() { return vehicle; }
    public String getLicensePlate() { return licensePlate; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public ParkingStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
