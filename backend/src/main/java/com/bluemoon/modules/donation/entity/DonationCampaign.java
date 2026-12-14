package com.bluemoon.modules.donation.entity;

import com.bluemoon.modules.user.entity.UserAccount;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity @Table(name="donation_campaigns")
public class DonationCampaign {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false, unique=true, length=32) private String code;
    @Column(nullable=false, length=150) private String name;
    @Column(nullable=false, length=500) private String purpose;
    @Column(name="starts_on", nullable=false) private LocalDate startsOn;
    @Column(name="ends_on", nullable=false) private LocalDate endsOn;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private CampaignStatus status=CampaignStatus.OPEN;
    @Version private long revision;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="created_by", nullable=false, updatable=false) private UserAccount createdBy;
    @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
    @Column(name="updated_at", nullable=false) private Instant updatedAt;
    protected DonationCampaign() {}
    public DonationCampaign(String code,String name,String purpose,LocalDate startsOn,LocalDate endsOn,UserAccount creator){ this.code=code;this.name=name;this.purpose=purpose;this.startsOn=startsOn;this.endsOn=endsOn;this.createdBy=creator; }
    @PrePersist void insert(){createdAt=updatedAt=Instant.now();}
    @PreUpdate void update(){updatedAt=Instant.now();}
    public void edit(String name,String purpose,LocalDate startsOn,LocalDate endsOn){this.name=name;this.purpose=purpose;this.startsOn=startsOn;this.endsOn=endsOn;}
    public void close(){status=CampaignStatus.CLOSED;}
    public Long getId(){return id;} public String getCode(){return code;} public String getName(){return name;} public String getPurpose(){return purpose;} public LocalDate getStartsOn(){return startsOn;} public LocalDate getEndsOn(){return endsOn;} public CampaignStatus getStatus(){return status;} public long getRevision(){return revision;} public Instant getCreatedAt(){return createdAt;}
}
