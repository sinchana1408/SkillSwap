package com.skillswap.entity;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity @Table(name="admin_audit_logs")
public class AdminAuditLog {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="admin_id",nullable=false,updatable=false) private Long adminId;
    @Column(name="action_type",length=50,nullable=false,updatable=false) private String action;
    @Column(name="target_type",length=30,nullable=false,updatable=false) private String targetType;
    @Column(name="target_id",nullable=false,updatable=false) private Long targetId;
    @Column(name="occurred_at",nullable=false,updatable=false) private LocalDateTime occurredAt;
    @Column(length=500,updatable=false) private String reason;
    @Column(name="change_summary",length=500,nullable=false,updatable=false) private String summary;
    @Column(length=20,nullable=false,updatable=false) private String outcome;
    @Column(name="correlation_id",length=64,updatable=false) private String correlationId;
    protected AdminAuditLog() {}
    public AdminAuditLog(long admin,String action,String target,long id,LocalDateTime time,String reason,String summary,String correlation) {
        this.adminId=admin;this.action=action;targetType=target;targetId=id;occurredAt=time;
        this.reason=reason;this.summary=summary;outcome="SUCCESS";correlationId=correlation;
    }
}

