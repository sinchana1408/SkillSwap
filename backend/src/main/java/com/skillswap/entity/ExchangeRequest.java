package com.skillswap.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "exchange_requests")
public class ExchangeRequest extends IdentifiedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receiver_id", nullable = false)
    private User receiver;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offered_skill_id", nullable = false)
    private Skill offeredSkill;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_skill_id", nullable = false)
    private Skill requestedSkill;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", length = 20, nullable = false)
    private ExchangeStatus status = ExchangeStatus.PENDING;
    @Version @Column(nullable = false)
    private long version;
    @Column(length = 1000) private String introduction;
    @Column(name = "cancellation_reason", length = 500) private String cancellationReason;
    @Column(name = "accepted_at") private LocalDateTime acceptedAt;
    @Column(name = "rejected_at") private LocalDateTime rejectedAt;
    @Column(name = "cancelled_at") private LocalDateTime cancelledAt;
    @Column(name = "completed_at") private LocalDateTime completedAt;
    @Column(name = "sender_completion_at") private LocalDateTime senderCompletionAt;
    @Column(name = "receiver_completion_at") private LocalDateTime receiverCompletionAt;
    @Column(name = "offered_skill_name", nullable = false, length = 100, updatable = false)
    private String offeredSkillName;
    @Column(name = "requested_skill_name", nullable = false, length = 100, updatable = false)
    private String requestedSkillName;
    @Column(name = "active_key", length = 100, unique = true)
    private String activeKey;

    protected ExchangeRequest() {}

    public ExchangeRequest(User sender, User receiver, Skill offeredSkill, Skill requestedSkill) {
        this(sender, receiver, offeredSkill, requestedSkill, null);
    }
    public ExchangeRequest(User sender, User receiver, Skill offeredSkill, Skill requestedSkill, String introduction) {
        this.sender = sender;
        this.receiver = receiver;
        this.offeredSkill = offeredSkill;
        this.requestedSkill = requestedSkill;
        this.offeredSkillName = offeredSkill.getName();
        this.requestedSkillName = requestedSkill.getName();
        this.introduction = introduction;
        this.activeKey = activeKey(sender.getId(), receiver.getId(), offeredSkill.getId(), requestedSkill.getId());
    }
    public static String activeKey(long sender, long receiver, long offered, long requested) {
        return sender < receiver ? sender + ":" + receiver + ":" + offered + ":" + requested
            : receiver + ":" + sender + ":" + requested + ":" + offered;
    }
    public void transition(ExchangeStatus next, LocalDateTime now, String reason) {
        status = next;
        switch (next) {
            case ACCEPTED -> acceptedAt = now;
            case REJECTED -> { rejectedAt = now; activeKey = null; }
            case CANCELLED -> { cancelledAt = now; cancellationReason = reason; activeKey = null; }
            case COMPLETED -> { completedAt = now; activeKey = null; }
            default -> throw new IllegalArgumentException("Unsupported transition");
        }
    }
    public User getSender() { return sender; }
    public User getReceiver() { return receiver; }
    public Skill getOfferedSkill() { return offeredSkill; }
    public Skill getRequestedSkill() { return requestedSkill; }
    public ExchangeStatus getStatus() { return status; }
    public long getVersion() { return version; }
    public String getIntroduction() { return introduction; }
    public String getCancellationReason() { return cancellationReason; }
    public String getOfferedSkillName() { return offeredSkillName; }
    public String getRequestedSkillName() { return requestedSkillName; }
    public LocalDateTime getAcceptedAt() { return acceptedAt; }
    public LocalDateTime getRejectedAt() { return rejectedAt; }
    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public LocalDateTime getSenderCompletionAt() { return senderCompletionAt; }
    public LocalDateTime getReceiverCompletionAt() { return receiverCompletionAt; }
    public void clearCompletionConfirmations() { senderCompletionAt=null; receiverCompletionAt=null; }
    public boolean confirmCompletion(long actor, LocalDateTime now) {
        if(sender.getId()==actor && senderCompletionAt==null) senderCompletionAt=now;
        if(receiver.getId()==actor && receiverCompletionAt==null) receiverCompletionAt=now;
        return senderCompletionAt!=null && receiverCompletionAt!=null;
    }
}

