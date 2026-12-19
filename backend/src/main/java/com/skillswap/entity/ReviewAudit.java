package com.skillswap.entity;
import jakarta.persistence.*;
import java.time.*;
@Entity @Table(name="review_audit")
public class ReviewAudit {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="review_id") private Review review;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="actor_id") private User actor;
    @Column(length=20,nullable=false) private String action;
    @Column(length=2000,nullable=false) private String snapshot;
    @Column(name="created_at",nullable=false) private LocalDateTime createdAt;
    protected ReviewAudit() {}
    public ReviewAudit(Review review,User actor,String action,String snapshot,LocalDateTime time) {
        this.review=review;this.actor=actor;this.action=action;this.snapshot=snapshot;this.createdAt=time;
    }
}
