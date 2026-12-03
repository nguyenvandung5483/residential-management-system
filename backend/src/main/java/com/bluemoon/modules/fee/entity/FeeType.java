package com.bluemoon.modules.fee.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.Instant;

@Entity
@Table(name = "fee_types")
public class FeeType {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 32, updatable = false)
    private String code;
    @Column(nullable = false, unique = true, length = 120)
    private String name;
    @Column(length = 500)
    private String description;
    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_method", nullable = false, updatable = false)
    private CalculationMethod calculationMethod = CalculationMethod.BY_AREA;
    @Column(nullable = false)
    private boolean active = true;
    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @UpdateTimestamp @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FeeType() {}
    public FeeType(String code, String name, String description) {
        this.code = code;
        update(name, description);
    }
    public void update(String name, String description) { this.name = name; this.description = description; }
    public void changeStatus(boolean active) { this.active = active; }
    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public CalculationMethod getCalculationMethod() { return calculationMethod; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
