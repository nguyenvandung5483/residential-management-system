package com.bluemoon.modules.resident.entity;

import com.bluemoon.modules.household.entity.Household;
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
@Table(name = "residents")
public class Resident {
    public static final String HEAD_RELATIONSHIP = "HEAD";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id", nullable = false)
    private Household household;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "birth_date", nullable = false)
    private LocalDate birthDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Gender gender;

    @Column(nullable = false, length = 60)
    private String relationship;

    @Column(length = 20)
    private String phone;

    @Column(name = "identity_number", length = 12, nullable = false, unique = true)
    private String identityNumber;

    @Column(nullable = false)
    private boolean active = true;

    @Column(length = 255)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Resident() {}

    public Resident(Household household, String fullName, LocalDate birthDate, Gender gender,
                    String relationship, String phone, String identityNumber, String note) {
        this.household = household;
        this.fullName = fullName;
        this.birthDate = birthDate;
        this.gender = gender;
        this.relationship = relationship;
        this.phone = phone;
        this.identityNumber = identityNumber;
        this.active = true;
        this.note = note;
    }

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public boolean isHead() {
        return HEAD_RELATIONSHIP.equals(relationship);
    }

    public void updateProfile(String fullName, LocalDate birthDate, Gender gender,
                              String relationship, String phone, String identityNumber, String note) {
        this.fullName = fullName;
        this.birthDate = birthDate;
        this.gender = gender;
        this.relationship = relationship;
        this.phone = phone;
        this.identityNumber = identityNumber;
        this.note = note;
    }

    public void updatePhone(String phone) {
        this.phone = phone;
    }

    public void assignRelationship(String relationship) {
        this.relationship = relationship;
    }

    public void deactivate(String note) {
        this.active = false;
        if (note != null) {
            String trimmed = note.strip();
            if (!trimmed.isEmpty()) {
                this.note = trimmed.length() > 255 ? trimmed.substring(0, 255) : trimmed;
            }
        }
    }

    public Long getId() { return id; }
    public Household getHousehold() { return household; }
    public String getFullName() { return fullName; }
    public LocalDate getBirthDate() { return birthDate; }
    public Gender getGender() { return gender; }
    public String getRelationship() { return relationship; }
    public String getPhone() { return phone; }
    public String getIdentityNumber() { return identityNumber; }
    public boolean isActive() { return active; }
    public String getNote() { return note; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
