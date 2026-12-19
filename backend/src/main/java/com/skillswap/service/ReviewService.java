package com.skillswap.service;
import com.skillswap.entity.*;
import com.skillswap.dto.*;
import com.skillswap.repository.*;
import com.skillswap.exception.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityNotFoundException;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class ReviewService {
    private final ReviewRepository reviews; private final ReviewAuditRepository audit;
    private final LearningSessionRepository sessions; private final ExchangeRequestRepository exchanges;
    private final UserRepository users; private final SafetyService safety; private final NotificationPublisher notices;
    private final Clock clock; private final ObjectMapper json; private final int editHours;
    public ReviewService(ReviewRepository r,ReviewAuditRepository a,LearningSessionRepository s,ExchangeRequestRepository e,
            UserRepository u,SafetyService safety,NotificationPublisher n,Clock clock,ObjectMapper json,
            @Value("${app.reviews.edit-hours:48}") int editHours){
        if(editHours<1 || editHours>720)throw new IllegalArgumentException("Invalid review edit window");
        reviews=r;audit=a;sessions=s;exchanges=e;users=u;this.safety=safety;notices=n;this.clock=clock;this.json=json;this.editHours=editHours;
    }
    private LocalDateTime now(){return LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC);}
    private static Instant utc(LocalDateTime t){return t==null?null:t.toInstant(ZoneOffset.UTC);}
    private static boolean eligible(LearningSession s){
        return s.getStatus()==SessionStatus.COMPLETED && s.getTeacherCompletedAt()!=null && s.getLearnerCompletedAt()!=null
            && s.getTeacher()!=null && s.getLearner()!=null && s.getSkill()!=null;
    }
    private Review.ReviewInput input(ReviewRequest r,ReviewerRole role){
        if(r.overall()<1||r.overall()>5||r.knowledge()<1||r.knowledge()>5||r.communication()<1||r.communication()>5||
            r.punctuality()<1||r.punctuality()>5 || (role==ReviewerRole.LEARNER &&
            (r.teaching()==null||r.teaching()<1||r.teaching()>5)) || (role==ReviewerRole.TEACHER && r.teaching()!=null))
            throw new InvalidRequestException("Provide valid ratings for your role.");
        Set<FeedbackCategory> allowed=role==ReviewerRole.LEARNER ?
            EnumSet.of(FeedbackCategory.CLEAR_EXPLANATIONS,FeedbackCategory.HELPFUL_EXAMPLES,FeedbackCategory.ENCOURAGING,
                FeedbackCategory.WELL_PREPARED,FeedbackCategory.CLEAR_COMMUNICATION,FeedbackCategory.ON_TIME,
                FeedbackCategory.NEEDS_MORE_CLARITY,FeedbackCategory.NEEDS_MORE_PRACTICE,FeedbackCategory.PACING,FeedbackCategory.SCHEDULING):
            EnumSet.of(FeedbackCategory.ACTIVE_PARTICIPATION,FeedbackCategory.PREPARED_LEARNER,
                FeedbackCategory.CLEAR_COMMUNICATION,FeedbackCategory.ON_TIME,FeedbackCategory.NEEDS_MORE_PRACTICE,
                FeedbackCategory.PACING,FeedbackCategory.SCHEDULING);
        if(r.feedback()==null || r.feedback().size()>6 || !allowed.containsAll(r.feedback()))
            throw new InvalidRequestException("Select feedback categories appropriate to your role.");
        return new Review.ReviewInput(r.overall(),r.knowledge(),r.communication(),r.punctuality(),r.teaching(),r.feedback());
    }
    private ReviewView view(Review r){
        return new ReviewView(r.getId(),r.getSession()==null?null:r.getSession().getId(),r.getExchange().getId(),
            r.getSkill()==null?null:r.getSkill().getId(),r.getSkill()==null?null:r.getSkill().getName(),
            r.getAuthor().getId(),r.getAuthor().getDisplayName(),r.getRecipient().getId(),r.getRecipient().getDisplayName(),
            r.getReviewerRole(),r.getRating(),r.getKnowledge(),r.getCommunication(),r.getPunctuality(),r.getTeaching(),
            Set.copyOf(r.getFeedback()),r.getStatus(),utc(r.getCreatedAt()),utc(r.getUpdatedAt()),r.getVersion());
    }
    private void audit(Review r,User actor,String action){
        try {audit.save(new ReviewAudit(r,actor,action,json.writeValueAsString(view(r)),now()));}
        catch(com.fasterxml.jackson.core.JsonProcessingException e){throw new IllegalStateException(e);}
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ReviewView submit(long actor,ReviewRequest request){
        long id=request.sessionId();
        long exchangeId=sessions.exchangeId(id).orElseThrow(EntityNotFoundException::new);
        var exchange=exchanges.lockById(exchangeId).orElseThrow(EntityNotFoundException::new);
        long a=exchange.getSender().getId(),b=exchange.getReceiver().getId();
        if(actor!=a && actor!=b)throw new EntityNotFoundException();
        User first=users.lockById(Math.min(a,b)).orElseThrow(EntityNotFoundException::new);
        User second=users.lockById(Math.max(a,b)).orElseThrow(EntityNotFoundException::new);
        if(!first.isActive() || !second.isActive())throw new EntityNotFoundException();
        safety.assertAllowed(a,b);
        var s=sessions.lockById(id).orElseThrow(EntityNotFoundException::new);
        if(!eligible(s))throw new ResourceConflictException("Only fully completed sessions can be reviewed.");
        boolean teacher=s.getTeacher().getId()==actor;
        if(!teacher && s.getLearner().getId()!=actor)throw new EntityNotFoundException();
        User author=first.getId()==actor?first:second, recipient=first.getId()==actor?second:first;
        if(reviews.existsBySessionIdAndAuthorId(id,actor))throw new ResourceConflictException("This session has already been reviewed.");
        ReviewerRole role=teacher?ReviewerRole.TEACHER:ReviewerRole.LEARNER;
        var r=reviews.saveAndFlush(new Review(s,author,recipient,role,input(request,role)));
        audit(r,author,"SUBMITTED");
        notices.publish(recipient,"REVIEW_RECEIVED","Review received","A session review was received.","REVIEW",r.getId(),"RECEIVED",null,null);
        return view(r);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ReviewView edit(long actor,long id,ReviewRequest req){
        var r=reviews.lockById(id).orElseThrow(EntityNotFoundException::new);
        if(r.getAuthor().getId()!=actor)throw new EntityNotFoundException();
        safety.assertAllowed(actor,r.getRecipient().getId());
        if(r.getStatus()!=ReviewStatus.PUBLISHED || r.getSession()==null || !r.getSession().getId().equals(req.sessionId()))
            throw new ResourceConflictException("This review cannot be edited.");
        if(!now().isBefore(r.getCreatedAt().plusHours(editHours)))throw new ResourceConflictException("The review edit window has closed.");
        r.update(input(req,r.getReviewerRole()));reviews.flush();audit(r,r.getAuthor(),"EDITED");return view(r);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void withdraw(long actor,long id){
        var r=reviews.lockById(id).orElseThrow(EntityNotFoundException::new);
        if(r.getAuthor().getId()!=actor)throw new EntityNotFoundException();
        if(r.getStatus()==ReviewStatus.WITHDRAWN)return;
        if(r.getStatus()!=ReviewStatus.PUBLISHED)throw new ResourceConflictException("This review cannot be withdrawn.");
        r.withdraw();reviews.flush();audit(r,r.getAuthor(),"WITHDRAWN");
    }
    // Reserved for a future authenticated moderation interface.
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void hide(long actor,long id){
        User moderator=users.findById(actor).filter(User::isActive).orElseThrow(EntityNotFoundException::new);
        if(moderator.getRole().getName()!=UserRole.ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("Administrator access required.");
        var r=reviews.lockById(id).orElseThrow(EntityNotFoundException::new);
        if(r.getStatus()==ReviewStatus.HIDDEN)return;
        if(r.getStatus()!=ReviewStatus.PUBLISHED)throw new ResourceConflictException("This review cannot be moderated.");
        r.hide();reviews.flush();audit(r,moderator,"HIDDEN");
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void restore(long actor,long id) {
        User moderator=users.findById(actor).filter(User::isActive).orElseThrow(EntityNotFoundException::new);
        if(moderator.getRole().getName()!=UserRole.ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("Administrator access required.");
        var r=reviews.lockById(id).orElseThrow(EntityNotFoundException::new);
        if(r.getStatus()==ReviewStatus.PUBLISHED)return;
        if(r.getStatus()!=ReviewStatus.HIDDEN || r.getSession()==null || !eligible(r.getSession()) ||
           r.getSkill()==null || r.getReviewerRole()==null || r.getKnowledge()==null ||
           r.getCommunication()==null || r.getPunctuality()==null ||
           (r.getReviewerRole()==ReviewerRole.LEARNER && r.getTeaching()==null))
            throw new ResourceConflictException("This review is not eligible for publication.");
        var s=r.getSession();
        boolean teacher=r.getReviewerRole()==ReviewerRole.TEACHER;
        if(!r.getSkill().getId().equals(s.getSkill().getId()) ||
           !r.getAuthor().getId().equals((teacher?s.getTeacher():s.getLearner()).getId()) ||
           !r.getRecipient().getId().equals((teacher?s.getLearner():s.getTeacher()).getId()))
            throw new ResourceConflictException("This review is not eligible for publication.");
        r.restore();reviews.flush();audit(r,moderator,"RESTORED");
    }
    private PageRequest page(int p,int n,String sort,Sort.Direction dir){
        return new PageParameters(p,n,sort,dir).toPageRequest(Set.of("createdAt","updatedAt","rating"));
    }
    @Transactional(readOnly=true) public PageResponse<ReviewView> submitted(long id,Integer rating,Long skill,int p,int n,String sort,Sort.Direction dir){
        return PageResponse.from(reviews.submitted(id,rating,skill,page(p,n,sort,dir)).map(this::view));
    }
    @Transactional(readOnly=true) public PageResponse<ReviewView> received(long id,Integer rating,Long skill,int p,int n,String sort,Sort.Direction dir){
        return PageResponse.from(reviews.received(id,rating,skill,page(p,n,sort,dir)).map(this::view));
    }
    private void publicUser(long actor,long id){
        safety.assertAllowed(actor,id);if(!users.existsByIdAndActiveTrue(id))throw new EntityNotFoundException();
    }
    @Transactional(readOnly=true) public PageResponse<PublicReviewView> published(long actor,long id,Integer rating,Long skill,int p,int n,String sort,Sort.Direction dir){
        publicUser(actor,id);return PageResponse.from(reviews.published(id,safety.excluded(actor),rating,skill,page(p,n,sort,dir)).map(r->
            new PublicReviewView(r.getId(),r.getSkill().getId(),r.getSkill().getName(),
                ProfileAssembler.publicName(r.getAuthor().getDisplayName(),r.getAuthor().getUsername()),r.getReviewerRole(),
                r.getRating(),r.getKnowledge(),r.getCommunication(),r.getPunctuality(),r.getTeaching(),Set.copyOf(r.getFeedback()),utc(r.getCreatedAt()))));
    }
    @Transactional(readOnly=true) public RatingSummary summary(long actor,long id){
        publicUser(actor,id);Object[] r=reviews.summary(id).get(0);
        return new RatingSummary(number(r[1]),count(r[0]),count(r[2]),count(r[3]),count(r[4]),count(r[5]),count(r[6]),
            number(r[7]),number(r[8]),number(r[9]),number(r[10]),sessions.completedCount(id));
    }
    private static long count(Object o){return o==null?0:((Number)o).longValue();}
    private static Double number(Object o){return o==null?null:((Number)o).doubleValue();}
    @Transactional(readOnly=true) public PageResponse<EligibleReview> eligibleSessions(long id,int p,int n){
        var rows=sessions.eligibleReviews(id,safety.excluded(id),new PageParameters(p,n,"startsAt",Sort.Direction.DESC).toPageRequest(Set.of("startsAt")));
        return PageResponse.from(rows.map(s->{boolean teacher=s.getTeacher().getId()==id;User other=teacher?s.getLearner():s.getTeacher();
            return new EligibleReview(s.getId(),s.getExchange().getId(),s.getSkill().getId(),s.getSkillName(),
                other.getId(),other.getDisplayName(),teacher?ReviewerRole.TEACHER:ReviewerRole.LEARNER,utc(s.getCompletedAt()));}));
    }
}
