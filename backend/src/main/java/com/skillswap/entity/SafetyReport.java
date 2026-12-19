package com.skillswap.entity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name="safety_reports")
public class SafetyReport extends IdentifiedEntity {
    public enum Target { USER, REVIEW, EXCHANGE }
    public enum Reason { HARASSMENT, SPAM, PERSONAL_INFORMATION, INAPPROPRIATE_CONTENT, OTHER,
        USER_CONDUCT, INAPPROPRIATE_REVIEW, INAPPROPRIATE_EXCHANGE, PRIVACY_CONCERN, OTHER_POLICY }
    public enum Status { OPEN, UNDER_REVIEW, RESOLVED, DISMISSED }
    public enum Action { NO_ACTION, HIDE_REVIEW, WARN_ACCOUNT, SUSPEND_ACCOUNT, CANCEL_PENDING, RESTORE_REVIEW }
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="reporter_id") private User reporter;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) @Column(name="target_type",length=20,nullable=false) private Target target;
    @Column(name="target_id",nullable=false) private Long targetId;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) @Column(length=40,nullable=false) private Reason reason;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) @Column(length=20,nullable=false) private Status status=Status.OPEN;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="assigned_admin_id") private User assignedAdmin;
    @Column(name="reviewed_at") private LocalDateTime reviewedAt;
    @Column(name="resolved_at") private LocalDateTime resolvedAt;
    @Column(name="moderation_notes",length=2000) private String notes;
    @Column(name="resolution_reason",length=500) private String resolutionReason;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) @Column(name="resolution_action",length=30) private Action action;
    @Version @Column(nullable=false) private long version;
    protected SafetyReport() {}
    public SafetyReport(User reporter,Target target,long id,Reason reason){this.reporter=reporter;this.target=target;this.targetId=id;this.reason=reason;}
    public void assign(User admin) {assignedAdmin=admin;}
    public void start(LocalDateTime time) {status=Status.UNDER_REVIEW;reviewedAt=time;}
    public void note(String note) {notes=note;}
    public void finish(boolean dismissed,Action action,String reason,LocalDateTime time) {
        status=dismissed?Status.DISMISSED:Status.RESOLVED;this.action=action;resolutionReason=reason;resolvedAt=time;
    }
    public Target getTarget(){return target;} public Long getTargetId(){return targetId;} public Reason getReason(){return reason;}
    public Status getStatus(){return status;} public User getAssignedAdmin(){return assignedAdmin;}
    public LocalDateTime getReviewedAt(){return reviewedAt;} public LocalDateTime getResolvedAt(){return resolvedAt;}
    public String getNotes(){return notes;} public String getResolutionReason(){return resolutionReason;} public Action getAction(){return action;}
}
