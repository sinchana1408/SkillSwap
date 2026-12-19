package com.skillswap.entity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.BatchSize;
import org.hibernate.type.SqlTypes;

@Entity @Table(name="reviews")
public class Review extends IdentifiedEntity {
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="exchange_id",nullable=false) private ExchangeRequest exchange;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="author_id",nullable=false) private User author;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="recipient_id",nullable=false) private User recipient;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="session_id") private LearningSession session;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="skill_id") private Skill skill;
    @Column(nullable=false) private int rating;
    @Column(name="comment",length=2000) private String comment;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) @Column(name="reviewer_role",length=12) private ReviewerRole reviewerRole;
    @Column(name="knowledge_rating") private Integer knowledge;
    @Column(name="communication_rating") private Integer communication;
    @Column(name="punctuality_rating") private Integer punctuality;
    @Column(name="teaching_rating") private Integer teaching;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) @Column(name="moderation_status",nullable=false,length=20)
    private ReviewStatus status=ReviewStatus.HIDDEN;
    @ElementCollection @BatchSize(size=32) @CollectionTable(name="review_feedback",joinColumns=@JoinColumn(name="review_id"))
    @Enumerated(EnumType.STRING) @Column(name="category",length=40) private Set<FeedbackCategory> feedback=new HashSet<>();
    @Version @Column(nullable=false) private long version;
    protected Review() {}
    // Legacy imports remain hidden until eligibility can be audited.
    public Review(ExchangeRequest exchange,User author,User recipient,int rating,String comment) {
        this.exchange=exchange;this.author=author;this.recipient=recipient;this.rating=rating;this.comment=comment;
    }
    public Review(LearningSession session,User author,User recipient,ReviewerRole role,ReviewInput input) {
        this.exchange=session.getExchange();this.session=session;this.skill=session.getSkill();
        this.author=author;this.recipient=recipient;this.reviewerRole=role;status=ReviewStatus.PUBLISHED;
        update(input);
    }
    public record ReviewInput(int overall,int knowledge,int communication,int punctuality,Integer teaching,Set<FeedbackCategory> feedback) {}
    public void update(ReviewInput input) {
        rating=input.overall();knowledge=input.knowledge();communication=input.communication();punctuality=input.punctuality();
        teaching=input.teaching();feedback.clear();feedback.addAll(input.feedback());
    }
    public void withdraw() { status=ReviewStatus.WITHDRAWN; }
    public void hide() { status=ReviewStatus.HIDDEN; }
    public void restore() { status=ReviewStatus.PUBLISHED; }
    public ExchangeRequest getExchange(){return exchange;} public User getAuthor(){return author;}
    public User getRecipient(){return recipient;} public LearningSession getSession(){return session;}
    public Skill getSkill(){return skill;} public int getRating(){return rating;} public String getComment(){return comment;}
    public ReviewerRole getReviewerRole(){return reviewerRole;} public Integer getKnowledge(){return knowledge;}
    public Integer getCommunication(){return communication;} public Integer getPunctuality(){return punctuality;}
    public Integer getTeaching(){return teaching;} public ReviewStatus getStatus(){return status;}
    public Set<FeedbackCategory> getFeedback(){return feedback;} public long getVersion(){return version;}
}
