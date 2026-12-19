package com.skillswap.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
public class Notification extends IdentifiedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "exchange_id")
    private ExchangeRequest exchange;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="session_id") private LearningSession session;
    @Column(name="event_key",length=100) private String eventKey;
    @Column(name = "type", length = 40, nullable = false) private String type;
    @Column(name = "message", length = 1000, nullable = false) private String message;
    @Column(name = "read_at") private LocalDateTime readAt;
    @Column(length=120) private String title;
    @Column(name="resource_type",length=20) private String resourceType;
    @Column(name="resource_id") private Long resourceId;
    @Column(name="dedupe_key",length=150) private String dedupeKey;
    @Column(name="dismissed_at") private LocalDateTime dismissedAt;

    protected Notification() {}
    public Notification(User user, String type, String message, LocalDateTime readAt) {
        this.user = user; this.type = type; this.message = message; this.readAt = readAt;
    }
    public Notification(User user, ExchangeRequest exchange, String type, String message) {
        this(user, type, message, null); this.exchange = exchange;
    }
    public Notification(User user,LearningSession session,String eventKey,String type,String message) {
        this(user,type,message,null); this.session=session; this.eventKey=eventKey;
    }
    public User getUser() { return user; }
    public ExchangeRequest getExchange() { return exchange; }
    public LearningSession getSession() { return session; }
    public String getType() { return type; }
    public String getMessage() { return message; }
    public LocalDateTime getReadAt() { return readAt; }
    public void markRead(LocalDateTime time) { this.readAt = time; }
    public void dismiss(LocalDateTime time) { dismissedAt=time; if(readAt==null)readAt=time; }
    public void describe(String title,String type,Long id,String key,ExchangeRequest exchange,LearningSession session) {
        this.title=title;resourceType=type;resourceId=id;dedupeKey=key;this.exchange=exchange;this.session=session;
    }
    public String getTitle(){return title==null?type:title;}
    public String getResourceType(){return resourceType;} public Long getResourceId(){return resourceId;}
    public LocalDateTime getDismissedAt(){return dismissedAt;}
    public String getDedupeKey(){return dedupeKey;}
}

