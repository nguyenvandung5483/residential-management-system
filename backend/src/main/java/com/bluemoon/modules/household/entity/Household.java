package com.bluemoon.modules.household.entity;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.user.entity.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "households")
public class Household {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apartment_id", nullable = false)
    private Apartment apartment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserAccount user;

    @Column(name = "move_in_date", nullable = false)
    private LocalDate moveInDate;

    @Column(name = "move_out_date")
    private LocalDate moveOutDate;

    @Column(length = 255)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Household() {}

    public Household(Apartment apartment, UserAccount user, LocalDate moveInDate, String note) {
        this.apartment = apartment;
        this.user = user;
        this.moveInDate = moveInDate;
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

    public boolean isResiding() {
        return moveOutDate == null;
    }

    public void updateDetails(LocalDate moveInDate, String note) {
        this.moveInDate = moveInDate;
        this.note = note;
    }

    public void assignUser(UserAccount user) {
        this.user = user;
    }

    public void markMovedOut(LocalDate moveOutDate) {
        this.moveOutDate = moveOutDate;
    }

    public Long getId() { return id; }
    public Apartment getApartment() { return apartment; }
    public UserAccount getUser() { return user; }
    public LocalDate getMoveInDate() { return moveInDate; }
    public LocalDate getMoveOutDate() { return moveOutDate; }
    public String getNote() { return note; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
