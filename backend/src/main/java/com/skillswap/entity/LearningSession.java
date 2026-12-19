package com.skillswap.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name="learning_sessions")
public class LearningSession extends IdentifiedEntity {
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="exchange_id",nullable=false)
    private ExchangeRequest exchange;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="proposer_id") private User proposer;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="teacher_id") private User teacher;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="learner_id") private User learner;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="skill_id") private Skill skill;
    @Column(name="skill_name",length=100) private String skillName;
    @Column(length=120) private String title;
    @Column(length=2000) private String objectives;
    @Column(name="starts_at",nullable=false) private LocalDateTime startsAt;
    @Column(name="ends_at",nullable=false) private LocalDateTime endsAt;
    @Column(name="duration_minutes") private Integer durationMinutes;
    @Column(name="display_timezone",length=64,nullable=false) private String displayTimezone="UTC";
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length=20,nullable=false) private SessionStatus status=SessionStatus.PROPOSED;
    @Column(name="confirmed_at") private LocalDateTime confirmedAt;
    @Column(name="cancelled_at") private LocalDateTime cancelledAt;
    @Column(name="completed_at") private LocalDateTime completedAt;
    @Column(name="cancellation_reason",length=500) private String cancellationReason;
    @Column(name="teacher_completed_at") private LocalDateTime teacherCompletedAt;
    @Column(name="learner_completed_at") private LocalDateTime learnerCompletedAt;
    @Version @Column(nullable=false) private long version;
    @Column(name="availability_acknowledged",nullable=false) private boolean availabilityAcknowledged;
    @Column(name="proposal_key",length=80) private String proposalKey;
    @Column(name="proposal_fingerprint",length=64) private String proposalFingerprint;

    protected LearningSession() {}
    // Retained for historical imports and existing persistence tests.
    public LearningSession(ExchangeRequest exchange,LocalDateTime startsAt,LocalDateTime endsAt) {
        this.exchange=exchange; this.startsAt=startsAt; this.endsAt=endsAt;
    }
    public LearningSession(ExchangeRequest exchange,User proposer,User teacher,User learner,Skill skill,String skillName,
            String title,String objectives,LocalDateTime start,LocalDateTime end,int duration,String zone,boolean acknowledged) {
        this(exchange,start,end); this.proposer=proposer; this.teacher=teacher; this.learner=learner; this.skill=skill;
        this.skillName=skillName; this.title=title; this.objectives=objectives; this.durationMinutes=duration;
        this.displayTimezone=zone; this.availabilityAcknowledged=acknowledged;
    }
    public void confirm(LocalDateTime now) { status=SessionStatus.CONFIRMED; confirmedAt=now; }
    public void identifyProposal(String key,String fingerprint) { proposalKey=key; proposalFingerprint=fingerprint; }
    public String getProposalFingerprint() { return proposalFingerprint; }
    public void decline() { status=SessionStatus.DECLINED; }
    public void cancel(LocalDateTime now,String reason) { status=SessionStatus.CANCELLED; cancelledAt=now; cancellationReason=reason; }
    public void proposeReschedule() { status=SessionStatus.PROPOSED; }
    public void restoreConfirmed() { status=SessionStatus.CONFIRMED; }
    public void replaceSchedule(LocalDateTime start,LocalDateTime end,int duration,String zone,LocalDateTime now) {
        startsAt=start; endsAt=end; durationMinutes=duration; displayTimezone=zone; confirmedAt=now; status=SessionStatus.CONFIRMED;
        teacherCompletedAt=null; learnerCompletedAt=null;
    }
    public boolean confirmCompletion(long actor,LocalDateTime now) {
        if(teacher.getId()==actor && teacherCompletedAt==null) teacherCompletedAt=now;
        if(learner.getId()==actor && learnerCompletedAt==null) learnerCompletedAt=now;
        if(teacherCompletedAt!=null && learnerCompletedAt!=null && status!=SessionStatus.COMPLETED) {
            status=SessionStatus.COMPLETED; completedAt=now; return true;
        }
        return false;
    }
    public ExchangeRequest getExchange() { return exchange; }
    public User getProposer() { return proposer; }
    public User getTeacher() { return teacher; }
    public User getLearner() { return learner; }
    public Skill getSkill() { return skill; }
    public String getSkillName() { return skillName; }
    public String getTitle() { return title; }
    public String getObjectives() { return objectives; }
    public LocalDateTime getStartsAt() { return startsAt; }
    public LocalDateTime getEndsAt() { return endsAt; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public String getDisplayTimezone() { return displayTimezone; }
    public SessionStatus getStatus() { return status; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public LocalDateTime getTeacherCompletedAt() { return teacherCompletedAt; }
    public LocalDateTime getLearnerCompletedAt() { return learnerCompletedAt; }
    public String getCancellationReason() { return cancellationReason; }
    public long getVersion() { return version; }
    public boolean isAvailabilityAcknowledged() { return availabilityAcknowledged; }
    public void setStatus(SessionStatus status) { this.status=status; }
}

