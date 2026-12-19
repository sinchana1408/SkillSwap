package com.skillswap.service;
import com.skillswap.dto.AdminDtos.*;
import com.skillswap.entity.*;
import com.skillswap.exception.*;
import com.skillswap.repository.*;
import jakarta.persistence.EntityNotFoundException;
import java.time.*;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@PreAuthorize("hasRole('ADMIN')")
public class AdminCommandService {
    private final UserRepository users; private final RoleRepository roles; private final RefreshTokenRepository tokens;
    private final CategoryRepository categories; private final SkillRepository skills; private final SafetyReportRepository reports;
    private final ExchangeRequestRepository exchanges; private final ReviewService reviews; private final NotificationPublisher notices;
    private final AdminAuditService audit; private final Clock clock; private final AdminQueryService queries;
    private final LearningSessionRepository sessions; private final SessionRescheduleRepository reschedules;
    public AdminCommandService(UserRepository u,RoleRepository r,RefreshTokenRepository t,CategoryRepository c,SkillRepository s,
        SafetyReportRepository p,ExchangeRequestRepository e,ReviewService v,NotificationPublisher n,AdminAuditService a,Clock k,AdminQueryService q,
        LearningSessionRepository ls,SessionRescheduleRepository rs) {
        users=u;roles=r;tokens=t;categories=c;skills=s;reports=p;exchanges=e;reviews=v;notices=n;audit=a;clock=k;queries=q;sessions=ls;reschedules=rs;
    }
    private LocalDateTime now(){return LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC);}
    private User admin(long id){
        return users.findWithRoleById(id).filter(u->u.isActive() && u.getRole().getName()==UserRole.ADMIN)
            .orElseThrow(()->new org.springframework.security.access.AccessDeniedException("Administrator access required."));
    }
    private static String name(String n){return n.strip().replaceAll("\\s+"," ");}
    private static String key(String n){return name(n).toLowerCase(Locale.ROOT);}
    private static String reason(String r){
        String result=AdminAuditService.safe(r);
        if(result==null || result.isBlank() || result.length()>500)throw new InvalidRequestException("Provide a valid reason.");
        return result;
    }
    public record CatalogView(long id,String name,String description,boolean active,Long categoryId) {}
    private CatalogView category(Category c){return new CatalogView(c.getId(),c.getName(),c.getDescription(),c.isActive(),null);}
    private CatalogView skill(Skill s){return new CatalogView(s.getId(),s.getName(),s.getDescription(),s.isActive(),s.getCategory().getId());}
    @Transactional public CatalogView saveCategory(long actor,Long id,Catalog req){
        admin(actor);String n=name(req.name());
        categories.findByNormalizedName(key(n)).filter(c->!c.getId().equals(id)).ifPresent(c->{throw new ResourceConflictException("Category name already exists.");});
        Category c=id==null?new Category(n,req.description().strip()):categories.findById(id).orElseThrow(EntityNotFoundException::new);
        c.update(n,req.description().strip());categories.saveAndFlush(c);
        audit.record(actor,id==null?"CATEGORY_CREATED":"CATEGORY_UPDATED","CATEGORY",c.getId(),null,"Category saved.");
        return category(c);
    }
    @Transactional public CatalogView categoryStatus(long actor,long id,boolean active){
        admin(actor);Category c=categories.findById(id).orElseThrow(EntityNotFoundException::new);
        c.setActive(active);audit.record(actor,"CATEGORY_STATUS","CATEGORY",id,null,active?"Activated.":"Deactivated.");return category(c);
    }
    @Transactional public CatalogView saveSkill(long actor,Long id,Catalog req){
        admin(actor);if(req.categoryId()==null)throw new InvalidRequestException("Select a category.");
        Category c=categories.findByIdAndActiveTrue(req.categoryId()).orElseThrow(()->new InvalidRequestException("Select an active category."));
        String n=name(req.name());
        skills.findByNormalizedName(key(n)).filter(s->!s.getId().equals(id)).ifPresent(s->{throw new ResourceConflictException("Skill name already exists.");});
        Skill s=id==null?new Skill(n,c):skills.findById(id).orElseThrow(EntityNotFoundException::new);
        s.update(n,req.description().strip(),c);skills.saveAndFlush(s);
        audit.record(actor,id==null?"SKILL_CREATED":"SKILL_UPDATED","SKILL",s.getId(),null,"Skill saved.");return skill(s);
    }
    @Transactional public CatalogView skillStatus(long actor,long id,boolean active){
        admin(actor);Skill s=skills.findById(id).orElseThrow(EntityNotFoundException::new);
        if(active && !s.getCategory().isActive())throw new ResourceConflictException("Activate the category first.");
        s.setActive(active);audit.record(actor,"SKILL_STATUS","SKILL",id,null,active?"Activated.":"Deactivated.");return skill(s);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void accountStatus(long actor,long id,boolean active,String why){
        roles.lockRole(UserRole.ADMIN).orElseThrow(EntityNotFoundException::new);
        admin(actor);
        if(actor==id && !active)throw new ResourceConflictException("You cannot suspend your own account.");
        User target=users.lockById(id).orElseThrow(EntityNotFoundException::new);
        if(target.isActive()==active)return;
        if(!active && target.getRole().getName()==UserRole.ADMIN && users.countByActiveTrueAndRoleName(UserRole.ADMIN)<=1)
            throw new ResourceConflictException("The last active administrator cannot be suspended.");
        String r=active?null:reason(why);
        target.setActive(active);
        if(!active){
            tokens.revokeUser(id,now());
            notices.publish(target,"ACCOUNT_SUSPENDED","Account status updated","Your account was suspended. Contact the platform operator for assistance.",
                "ACCOUNT",id,"SUSPENDED_"+target.getTokenVersion(),null,null);
        }
        audit.record(actor,active?"ACCOUNT_REACTIVATED":"ACCOUNT_SUSPENDED","USER",id,r,active?"Account reactivated.":"Account suspended and tokens revoked.");
    }
    private SafetyReport report(long id){return reports.lockById(id).orElseThrow(EntityNotFoundException::new);}
    private static void unfinished(SafetyReport r){
        if(r.getStatus()!=SafetyReport.Status.OPEN && r.getStatus()!=SafetyReport.Status.UNDER_REVIEW)
            throw new ResourceConflictException("This report has already been closed.");
    }
    private static void assigned(long actor,SafetyReport r){
        if(r.getAssignedAdmin()==null || r.getAssignedAdmin().getId()!=actor)
            throw new ResourceConflictException("Assign the report to yourself before reviewing it.");
    }
    public record ReportView(long id,Object target,long targetId,Object reason,Object status,Long assignedAdminId,
        LocalDateTime createdAt,LocalDateTime reviewedAt,LocalDateTime resolvedAt,String notes,String resolutionReason,Object action) {}
    private ReportView reportView(SafetyReport r){
        return new ReportView(r.getId(),r.getTarget(),r.getTargetId(),r.getReason(),r.getStatus(),
            r.getAssignedAdmin()==null?null:r.getAssignedAdmin().getId(),r.getCreatedAt(),r.getReviewedAt(),r.getResolvedAt(),
            r.getNotes(),r.getResolutionReason(),r.getAction());
    }
    @Transactional public ReportView reportDetails(long actor,long id){
        admin(actor);var r=report(id);
        audit.record(actor,"REPORT_ACCESSED","REPORT",id,null,"Confidential report viewed.");
        return reportView(r);
    }
    @Transactional public ReportView assign(long actor,long id,long assignee){
        admin(actor);User a=admin(assignee);var r=report(id);unfinished(r);r.assign(a);
        audit.record(actor,"REPORT_ASSIGNED","REPORT",id,null,"Report assignment updated.");return reportView(r);
    }
    @Transactional public ReportView start(long actor,long id){
        admin(actor);var r=report(id);unfinished(r);assigned(actor,r);
        if(r.getStatus()!=SafetyReport.Status.OPEN)throw new ResourceConflictException("Investigation already started.");
        r.start(now());audit.record(actor,"REPORT_REVIEW_STARTED","REPORT",id,null,"Investigation started.");return reportView(r);
    }
    @Transactional public ReportView note(long actor,long id,String text){
        admin(actor);var r=report(id);unfinished(r);assigned(actor,r);
        if(r.getStatus()!=SafetyReport.Status.UNDER_REVIEW)throw new ResourceConflictException("Start the investigation first.");
        String next=(r.getNotes()==null?"":r.getNotes()+"\n")+now()+" UTC · Admin "+actor+" · "+AdminAuditService.safe(text);
        if(next.length()>2000)throw new InvalidRequestException("Report notes are at their size limit.");
        r.note(next);audit.record(actor,"REPORT_NOTE_ADDED","REPORT",id,null,"Internal note added.");return reportView(r);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ReportView resolve(long actor,long id,Resolution req,boolean dismiss){
        admin(actor);var r=report(id);unfinished(r);assigned(actor,r);
        if(r.getStatus()!=SafetyReport.Status.UNDER_REVIEW)throw new ResourceConflictException("Start the investigation first.");
        String why=reason(req.reason());var action=req.action();
        if(dismiss && action!=SafetyReport.Action.NO_ACTION)throw new InvalidRequestException("Dismissal cannot apply a moderation action.");
        if(!dismiss) switch(action){
            case NO_ACTION -> {}
            case HIDE_REVIEW,RESTORE_REVIEW -> {
                if(r.getTarget()!=SafetyReport.Target.REVIEW)throw new InvalidRequestException("This action requires a review report.");
                moderateReview(actor,r.getTargetId(),action==SafetyReport.Action.RESTORE_REVIEW,why);
            }
            case WARN_ACCOUNT,SUSPEND_ACCOUNT -> {
                if(r.getTarget()!=SafetyReport.Target.USER)throw new InvalidRequestException("This action requires a user report.");
                if(action==SafetyReport.Action.SUSPEND_ACCOUNT)accountStatus(actor,r.getTargetId(),false,why);
                else {
                    User u=users.lockById(r.getTargetId()).orElseThrow(EntityNotFoundException::new);
                    notices.publish(u,"ACCOUNT_WARNING","Account reminder","Please review the SkillSwap community guidelines.",
                        "REPORT",id,"WARNING",null,null);
                    audit.record(actor,"ACCOUNT_WARNING","USER",u.getId(),why,"Account warning issued.");
                }
            }
            case CANCEL_PENDING -> {
                if(r.getTarget()!=SafetyReport.Target.EXCHANGE)throw new InvalidRequestException("This action requires an exchange report.");
                cancelExchange(actor,r.getTargetId(),why);
            }
        }
        r.finish(dismiss,action,why,now());
        audit.record(actor,dismiss?"REPORT_DISMISSED":"REPORT_RESOLVED","REPORT",id,why,"Report closed with "+action+".");
        return reportView(r);
    }
    @Transactional public void moderateReview(long actor,long id,boolean restore,String why){
        admin(actor);String r=reason(why);
        if(restore)reviews.restore(actor,id);else reviews.hide(actor,id);
        audit.record(actor,restore?"REVIEW_RESTORED":"REVIEW_HIDDEN","REVIEW",id,r,restore?"Review restored.":"Review hidden.");
    }
    @Transactional public Map<String,Object> reviewDetails(long actor,long id){
        admin(actor);var view=queries.review(id);
        audit.record(actor,"REVIEW_ACCESSED","REVIEW",id,null,"Restricted review details viewed.");return view;
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void cancelExchange(long actor,long id,String why){
        admin(actor);String r=reason(why);
        var e=exchanges.lockById(id).orElseThrow(EntityNotFoundException::new);
        if(e.getStatus()!=ExchangeStatus.PENDING ||
           sessions.countByExchangeIdAndStatusIn(id,List.of(SessionStatus.PROPOSED,SessionStatus.CONFIRMED))>0)
            throw new ResourceConflictException("Only pending exchanges without active sessions can be cancelled.");
        e.transition(ExchangeStatus.CANCELLED,now(),"Cancelled by moderation.");
        notices.exchange(e.getSender(),e,"EXCHANGE_CANCELLED","An exchange request was cancelled.");
        notices.exchange(e.getReceiver(),e,"EXCHANGE_CANCELLED","An exchange request was cancelled.");
        audit.record(actor,"EXCHANGE_CANCELLED","EXCHANGE",id,r,"Pending exchange cancelled.");
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void cancelSession(long actor,long id,String why){
        admin(actor);String r=reason(why);
        long exchangeId=sessions.exchangeId(id).orElseThrow(EntityNotFoundException::new);
        var e=exchanges.lockById(exchangeId).orElseThrow(EntityNotFoundException::new);
        long a=e.getSender().getId(),b=e.getReceiver().getId();
        users.lockById(Math.min(a,b)).orElseThrow(EntityNotFoundException::new);
        users.lockById(Math.max(a,b)).orElseThrow(EntityNotFoundException::new);
        var s=sessions.lockById(id).orElseThrow(EntityNotFoundException::new);
        if((s.getStatus()!=SessionStatus.PROPOSED && s.getStatus()!=SessionStatus.CONFIRMED) || !s.getStartsAt().isAfter(now()))
            throw new ResourceConflictException("Only upcoming proposed or confirmed sessions can be cancelled.");
        reschedules.findByPendingSessionId(id).ifPresent(p->p.decide(RescheduleStatus.CANCELLED,now()));
        s.cancel(now(),"Cancelled by moderation.");
        notices.session(e.getSender(),s,"CANCELLED","SESSION_CANCELLED","A learning session was cancelled.");
        notices.session(e.getReceiver(),s,"CANCELLED","SESSION_CANCELLED","A learning session was cancelled.");
        audit.record(actor,"SESSION_CANCELLED","SESSION",id,r,"Upcoming session cancelled.");
    }
}

