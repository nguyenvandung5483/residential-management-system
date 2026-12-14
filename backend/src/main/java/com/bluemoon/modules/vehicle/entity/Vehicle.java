package com.bluemoon.modules.vehicle.entity;

import com.bluemoon.modules.household.entity.Household;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "vehicles")
public class Vehicle {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id", nullable = false, updatable = false)
    private Household household;
    @Column(name = "license_plate", nullable = false, length = 20)
    private String licensePlate;
    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false, length = 20)
    private VehicleType vehicleType;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    protected Vehicle() {}
    public Vehicle(Household household, String licensePlate, VehicleType vehicleType) {
        this.household = Objects.requireNonNull(household);
        this.licensePlate = LicensePlate.normalize(licensePlate);
        this.vehicleType = Objects.requireNonNull(vehicleType);
    }
    @PrePersist void prePersist() { createdAt = Instant.now(); }
    public void update(Household household, String plate, VehicleType type) {
        Objects.requireNonNull(household);
        if (!Objects.equals(this.household.getId(), household.getId())) throw new IllegalArgumentException("Vehicle household is immutable");
        this.licensePlate = LicensePlate.normalize(plate);
        this.vehicleType = Objects.requireNonNull(type);
    }
    public Long getId() { return id; }
    public Household getHousehold() { return household; }
    public String getLicensePlate() { return licensePlate; }
    public VehicleType getVehicleType() { return vehicleType; }
    public Instant getCreatedAt() { return createdAt; }
}
