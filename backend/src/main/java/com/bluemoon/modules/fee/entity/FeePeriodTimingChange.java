package com.bluemoon.modules.fee.entity;

import com.bluemoon.modules.user.entity.UserAccount;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import java.time.*;

@Entity
@Table(name="fee_period_timing_changes")
public class FeePeriodTimingChange {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="fee_period_id",nullable=false,updatable=false) private FeePeriod period;
    @Column(nullable=false,updatable=false) private long revision;
    @Column(name="previous_end_date",updatable=false) private LocalDate previousEndDate;
    @Column(name="new_end_date",nullable=false,updatable=false) private LocalDate newEndDate;
    @Column(name="previous_due_date",updatable=false) private LocalDate previousDueDate;
    @Column(name="new_due_date",updatable=false) private LocalDate newDueDate;
    @Column(length=500,updatable=false) private String reason;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="changed_by",nullable=false,updatable=false) private UserAccount changedBy;
    @CreationTimestamp @Column(name="changed_at",nullable=false,updatable=false) private Instant changedAt;
    protected FeePeriodTimingChange() {}
    public FeePeriodTimingChange(FeePeriod period,LocalDate previous,LocalDate next,LocalDate previousDue,String reason,UserAccount actor) {
        this.period=period;this.revision=period.getTimingRevision();this.previousEndDate=previous;this.newEndDate=next;this.previousDueDate=previousDue;this.newDueDate=period.getDueDate();this.reason=reason;this.changedBy=actor;
    }
    public Long getId() { return id; }
    public long getRevision() { return revision; }
    public LocalDate getPreviousEndDate() { return previousEndDate; }
    public LocalDate getNewEndDate() { return newEndDate; }
    public LocalDate getPreviousDueDate() { return previousDueDate; }
    public LocalDate getNewDueDate() { return newDueDate; }
    public String getReason() { return reason; }
    public UserAccount getChangedBy() { return changedBy; }
    public Instant getChangedAt() { return changedAt; }
}
