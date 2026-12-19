package com.skillswap.entity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name="system_announcements")
public class SystemAnnouncement extends IdentifiedEntity {
    public enum Kind {
        MAINTENANCE_NOTICE("Maintenance notice","A platform maintenance update is available."),
        FEATURE_UPDATE("Feature update","A SkillSwap feature update is available."), CUSTOM("",""); 
        private final String title,message;
        Kind(String title,String message){this.title=title;this.message=message;}
        public String title(){return title;} public String message(){return message;}
    }
    public enum Status { DRAFT, SCHEDULED, PUBLISHED, ARCHIVED }
    public enum Audience { ALL, USERS, ADMINS }
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="author_id") private User author;
    @Column(name="request_key",length=36,nullable=false) private String requestKey;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) @Column(length=30,nullable=false) private Kind kind;
    @Column(length=120) private String title;
    @Column(length=1000) private String message;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) @Column(length=20,nullable=false) private Audience audience=Audience.ALL;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) @Column(length=20,nullable=false) private Status status=Status.DRAFT;
    @Column(name="scheduled_at") private LocalDateTime scheduledAt;
    @Column(name="expires_at") private LocalDateTime expiresAt;
    @Column(name="published_at") private LocalDateTime publishedAt;
    @Version @Column(nullable=false) private long version;
    protected SystemAnnouncement(){}
    public SystemAnnouncement(User author,String key,Kind kind){
        this.author=author;requestKey=key;this.kind=kind;title=kind.title();message=kind.message();status=Status.PUBLISHED;
    }
    public SystemAnnouncement(User author,String key,String title,String message,Audience audience,LocalDateTime scheduled,LocalDateTime expires){
        this.author=author;requestKey=key;kind=Kind.CUSTOM;edit(title,message,audience,scheduled,expires);
    }
    public void edit(String title,String message,Audience audience,LocalDateTime scheduled,LocalDateTime expires){
        this.title=title;this.message=message;this.audience=audience;scheduledAt=scheduled;expiresAt=expires;
    }
    public void schedule(){status=Status.SCHEDULED;}
    public void publish(LocalDateTime time){status=Status.PUBLISHED;publishedAt=time;}
    public void archive(){status=Status.ARCHIVED;}
    public Kind getKind(){return kind;} public User getAuthor(){return author;}
    public String getTitle(){return title;} public String getMessage(){return message;}
    public Audience getAudience(){return audience;} public Status getStatus(){return status;}
    public LocalDateTime getScheduledAt(){return scheduledAt;} public LocalDateTime getExpiresAt(){return expiresAt;}
    public LocalDateTime getPublishedAt(){return publishedAt;}
}

