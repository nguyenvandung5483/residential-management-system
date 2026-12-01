package com.bluemoon.modules.household.entity;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.resident.entity.Resident;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "households")
public class Household {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true)
    private com.bluemoon.modules.user.entity.UserAccount user;

    public com.bluemoon.modules.user.entity.UserAccount getUser() { return user; }
    public void assignUser(com.bluemoon.modules.user.entity.UserAccount user) { this.user = user; }
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "apartment_id", unique = true)
    private Apartment apartment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "representative_resident_id", unique = true)
    private Resident representative;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HouseholdStatus status = HouseholdStatus.ACTIVE;

    @Column(name = "move_in_date")
    private LocalDate moveInDate;

    @Column(length = 255)
    private String note;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Household() {}

    public Household(String code, Apartment apartment, HouseholdStatus status, LocalDate moveInDate, String note) {
        this.code = code;
        this.apartment = apartment;
        this.status = status;
        this.moveInDate = moveInDate;
        this.note = note;
    }

    public void updateDetails(LocalDate moveInDate, String note) {
        this.moveInDate = moveInDate;
        this.note = note;
    }

    public void assignRepresentative(Resident representative) {
        this.representative = representative;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public Apartment getApartment() { return apartment; }
    public Resident getRepresentative() { return representative; }
    public HouseholdStatus getStatus() { return status; }
    public LocalDate getMoveInDate() { return moveInDate; }
    public String getNote() { return note; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
