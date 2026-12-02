package com.bluemoon.modules.household.entity;

import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.user.entity.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "residence_registrations")
public class ResidenceRegistration {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resident_id", nullable = false)
    private Resident resident;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "household_id", nullable = false)
    private Household household;

    @Enumerated(EnumType.STRING)
    @Column(name = "registration_type", nullable = false, length = 32)
    private RegistrationType registrationType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RegistrationStatus status = RegistrationStatus.ACTIVE;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "address_or_destination", length = 255)
    private String addressOrDestination;

    @Column(nullable = false, length = 500)
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registered_by", nullable = false)
    private UserAccount registeredBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ended_by")
    private UserAccount endedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ResidenceRegistration() {}

    public ResidenceRegistration(
            Resident resident,
            Household household,
            RegistrationType registrationType,
            LocalDate startDate,
            LocalDate endDate,
            String addressOrDestination,
            String reason,
            UserAccount registeredBy) {
        this.resident = resident;
        this.household = household;
        this.registrationType = registrationType;
        this.status = RegistrationStatus.ACTIVE;
        this.startDate = startDate;
        this.endDate = endDate;
        this.addressOrDestination = addressOrDestination;
        this.reason = reason;
        this.registeredBy = registeredBy;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public String effectiveState(LocalDate asOfDate) {
        LocalDate target = asOfDate == null ? LocalDate.now() : asOfDate;
        if (status == RegistrationStatus.CANCELLED) {
            return "CANCELLED";
        }
        if (status == RegistrationStatus.ENDED) {
            return "ENDED";
        }
        if (startDate.isAfter(target)) {
            return "UPCOMING";
        }
        if (endDate != null && endDate.isBefore(target)) {
            return "EXPIRED";
        }
        return "EFFECTIVE";
    }

    public void closeOnDate(UserAccount actor, LocalDate effectiveDate) {
        if (effectiveDate.isBefore(startDate)) {
            this.status = RegistrationStatus.CANCELLED;
        } else {
            this.status = RegistrationStatus.ENDED;
            if (this.endDate == null || effectiveDate.isBefore(this.endDate)) {
                this.endDate = effectiveDate;
            }
        }
        this.endedBy = actor;
    }

    public Long getId() { return id; }
    public Resident getResident() { return resident; }
    public Household getHousehold() { return household; }
    public RegistrationType getRegistrationType() { return registrationType; }
    public RegistrationStatus getStatus() { return status; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public String getAddressOrDestination() { return addressOrDestination; }
    public String getReason() { return reason; }
    public UserAccount getRegisteredBy() { return registeredBy; }
    public UserAccount getEndedBy() { return endedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
