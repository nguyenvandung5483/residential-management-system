package com.bluemoon.modules.resident.entity;

import com.bluemoon.modules.household.entity.Household;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "residents")
public class Resident {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "household_id")
    private Household household;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    private Gender gender;

    @Column(nullable = false, length = 60)
    private String relationship;

    @Column(length = 20)
    private String phone;

    @Column(name = "national_id", unique = true, length = 20)
    private String nationalId;

    @Column(length = 254)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ResidentStatus status = ResidentStatus.RESIDING;

    @Column(length = 255)
    private String note;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Resident() {}

    public Resident(Household household, String fullName, LocalDate dateOfBirth, Gender gender,
            String relationship, String phone, String nationalId, String email, ResidentStatus status, String note) {
        this.household = household;
        this.fullName = fullName;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.relationship = relationship;
        this.phone = phone;
        this.nationalId = nationalId;
        this.email = email;
        this.status = status;
        this.note = note;
    }

    public void updateProfile(String fullName, LocalDate dateOfBirth, Gender gender,
            String relationship, String phone, String nationalId, String email, ResidentStatus status, String note) {
        this.fullName = fullName;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.relationship = relationship;
        this.phone = phone;
        this.nationalId = nationalId;
        this.email = email;
        this.status = status;
        this.note = note;
    }

    public void changeRelationship(String relationship) {
        this.relationship = relationship;
    }

    public Long getId() { return id; }
    public Household getHousehold() { return household; }
    public String getFullName() { return fullName; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public Gender getGender() { return gender; }
    public String getRelationship() { return relationship; }
    public String getPhone() { return phone; }
    public String getNationalId() { return nationalId; }
    public String getEmail() { return email; }
    public ResidentStatus getStatus() { return status; }
    public String getNote() { return note; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
