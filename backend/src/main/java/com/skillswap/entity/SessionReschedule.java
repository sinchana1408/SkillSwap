package com.skillswap.entity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name="session_reschedules")
public class SessionReschedule extends IdentifiedEntity {
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="session_id",nullable=false) private LearningSession session;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="proposer_id",nullable=false) private User proposer;
    @Column(name="starts_at",nullable=false) private LocalDateTime startsAt;
    @Column(name="ends_at",nullable=false) private LocalDateTime endsAt;
    @Column(name="display_timezone",length=64,nullable=false) private String timezone;
    @Column(name="previous_start",nullable=false) private LocalDateTime previousStart;
    @Column(name="previous_end",nullable=false) private LocalDateTime previousEnd;
    @Column(name="previous_timezone",length=64,nullable=false) private String previousTimezone;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) @Column(length=20,nullable=false) private RescheduleStatus status;
    @Column(name="pending_session_id",unique=true) private Long pendingSessionId;
    @Column(name="decided_at") private LocalDateTime decidedAt;
    @Column(name="availability_acknowledged",nullable=false) private boolean availabilityAcknowledged;
    protected SessionReschedule() {}
    public SessionReschedule(LearningSession session,User proposer,LocalDateTime start,LocalDateTime end,String timezone,boolean acknowledged) {
        this.session=session; this.proposer=proposer; startsAt=start; endsAt=end; this.timezone=timezone;
        previousStart=session.getStartsAt(); previousEnd=session.getEndsAt(); previousTimezone=session.getDisplayTimezone();
        availabilityAcknowledged=acknowledged;
        status=RescheduleStatus.PENDING; pendingSessionId=session.getId();
    }
    public void decide(RescheduleStatus next,LocalDateTime now) { status=next; pendingSessionId=null; decidedAt=now; }
    public User getProposer() { return proposer; }
    public LearningSession getSession() { return session; }
    public LocalDateTime getStartsAt() { return startsAt; }
    public LocalDateTime getEndsAt() { return endsAt; }
    public String getTimezone() { return timezone; }
    public LocalDateTime getPreviousStart() { return previousStart; }
    public LocalDateTime getPreviousEnd() { return previousEnd; }
    public String getPreviousTimezone() { return previousTimezone; }
    public boolean isAvailabilityAcknowledged() { return availabilityAcknowledged; }
    public RescheduleStatus getStatus() { return status; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
}

