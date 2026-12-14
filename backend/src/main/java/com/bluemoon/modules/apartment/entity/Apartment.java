package com.bluemoon.modules.apartment.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "apartments")
public class Apartment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 32)
    private String code;
    @Column(nullable = false)
    private int floor;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal area;
    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @UpdateTimestamp @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Apartment() {}
    public void update(String code, int floor, BigDecimal area) {
        this.code = code;
        this.floor = floor;
        this.area = area.setScale(2);
    }
    public Long getId() { return id; }
    public String getCode() { return code; }
    public int getFloor() { return floor; }
    public BigDecimal getArea() { return area; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
