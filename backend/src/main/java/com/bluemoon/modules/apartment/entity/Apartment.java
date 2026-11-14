package com.bluemoon.modules.apartment.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "apartments")
public class Apartment {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_user_id")
    private com.bluemoon.modules.user.entity.UserAccount owner;

    public com.bluemoon.modules.user.entity.UserAccount getOwner() { return owner; }
    public void assignOwner(com.bluemoon.modules.user.entity.UserAccount owner) { this.owner = owner; }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 32)
    private String code;
    @Column(nullable = false)
    private int floor;
    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal area;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private ApartmentStatus status;
    @Column(name = "payer_name", length = 120)
    private String payerName;
    @Column(name = "payer_phone", length = 20)
    private String payerPhone;
    @Column(name = "payer_address", length = 255)
    private String payerAddress;
    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @UpdateTimestamp @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Apartment() {}
    public void update(String code, int floor, BigDecimal area, ApartmentStatus status,
            String payerName, String payerPhone, String payerAddress) {
        this.code = code;
        this.floor = floor;
        this.area = area.setScale(2);
        this.status = status;
        this.payerName = payerName;
        this.payerPhone = payerPhone;
        this.payerAddress = payerAddress;
    }
    public Long getId() { return id; }
    public String getCode() { return code; }
    public int getFloor() { return floor; }
    public BigDecimal getArea() { return area; }
    public ApartmentStatus getStatus() { return status; }
    public String getPayerName() { return payerName; }
    public String getPayerPhone() { return payerPhone; }
    public String getPayerAddress() { return payerAddress; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
