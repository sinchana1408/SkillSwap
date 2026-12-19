package com.skillswap.service;
import com.skillswap.dto.AdminDtos.Announcement;
import com.skillswap.entity.*;
import com.skillswap.repository.*;
import com.skillswap.exception.*;
import com.skillswap.util.CoordinationText;
import jakarta.persistence.EntityNotFoundException;
import java.time.*;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAnnouncementService {
    private final SystemAnnouncementRepository announcements; private final UserRepository users;
    private final NotificationPublisher notices; private final AdminAuditService audit; private final Clock clock;
    public AdminAnnouncementService(SystemAnnouncementRepository a,UserRepository u,NotificationPublisher n,AdminAuditService l,Clock c){
        announcements=a;users=u;notices=n;audit=l;clock=c;
    }
    private LocalDateTime now(){return LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC);}
    private User admin(long id){
        return users.findWithRoleById(id).filter(u->u.isActive() && u.getRole().getName()==UserRole.ADMIN)
            .orElseThrow(()->new org.springframework.security.access.AccessDeniedException("Administrator access required."));
    }
    private void validate(Announcement a){
        if(CoordinationText.containsContactOrLocation(a.title()) || CoordinationText.containsContactOrLocation(a.message()) ||
           (a.title()+a.message()).matches("(?s).*\\p{Cntrl}.*"))
            throw new InvalidRequestException("Use plain text without contact details or links.");
        if(a.expiresAt()!=null && (!a.expiresAt().isAfter(now()) ||
           (a.scheduledAt()!=null && !a.expiresAt().isAfter(a.scheduledAt()))))
            throw new InvalidRequestException("Expiration must follow publication and the current time.");
    }
    public record View(long id,String title,String message,Object audience,Object status,LocalDateTime scheduledAt,
        LocalDateTime expiresAt,LocalDateTime publishedAt,LocalDateTime createdAt) {}
    private View view(SystemAnnouncement a){return new View(a.getId(),a.getTitle(),a.getMessage(),a.getAudience(),a.getStatus(),
        a.getScheduledAt(),a.getExpiresAt(),a.getPublishedAt(),a.getCreatedAt());}
    @PreAuthorize("hasRole('ADMIN')") @Transactional
    public View create(long actor,Announcement a){
        User author=admin(actor);validate(a);
        var s=announcements.saveAndFlush(new SystemAnnouncement(author,UUID.randomUUID().toString(),a.title().strip(),
            a.message().strip(),SystemAnnouncement.Audience.valueOf(a.audience().name()),a.scheduledAt(),a.expiresAt()));
        audit.record(actor,"ANNOUNCEMENT_CREATED","ANNOUNCEMENT",s.getId(),null,"Draft created.");return view(s);
    }
    @PreAuthorize("hasRole('ADMIN')") @Transactional
    public View edit(long actor,long id,Announcement a){
        admin(actor);validate(a);var s=announcements.lockById(id).orElseThrow(EntityNotFoundException::new);
        if(s.getStatus()!=SystemAnnouncement.Status.DRAFT)throw new ResourceConflictException("Only drafts can be edited.");
        s.edit(a.title().strip(),a.message().strip(),SystemAnnouncement.Audience.valueOf(a.audience().name()),a.scheduledAt(),a.expiresAt());
        audit.record(actor,"ANNOUNCEMENT_UPDATED","ANNOUNCEMENT",id,null,"Draft updated.");return view(s);
    }
    @PreAuthorize("hasRole('ADMIN')") @Transactional
    public View publish(long actor,long id){
        admin(actor);var s=announcements.lockById(id).orElseThrow(EntityNotFoundException::new);
        if(s.getStatus()==SystemAnnouncement.Status.PUBLISHED || s.getStatus()==SystemAnnouncement.Status.SCHEDULED)return view(s);
        if(s.getStatus()!=SystemAnnouncement.Status.DRAFT)throw new ResourceConflictException("Archived announcements cannot be published.");
        if(s.getExpiresAt()!=null && !s.getExpiresAt().isAfter(now()))throw new ResourceConflictException("Announcement has expired.");
        if(s.getScheduledAt()!=null && s.getScheduledAt().isAfter(now())){
            s.schedule();audit.record(actor,"ANNOUNCEMENT_SCHEDULED","ANNOUNCEMENT",id,null,"Publication scheduled.");
        } else deliver(s,actor);
        return view(s);
    }
    private void deliver(SystemAnnouncement s,long actor){
        s.publish(now());int page=0;boolean more;
        do {
            var batch=users.findByActiveTrueOrderByIdAsc(PageRequest.of(page++,100));
            for(User u:batch){
                UserRole role=u.getRole().getName();
                if(s.getAudience()==SystemAnnouncement.Audience.USERS && role!=UserRole.USER ||
                   s.getAudience()==SystemAnnouncement.Audience.ADMINS && role!=UserRole.ADMIN)continue;
                notices.publish(u,"SYSTEM_ANNOUNCEMENT",s.getTitle(),s.getMessage(),"SYSTEM",s.getId(),"ANNOUNCEMENT",null,null);
            }
            more=batch.hasNext();
        } while(more);
        audit.record(actor,"ANNOUNCEMENT_PUBLISHED","ANNOUNCEMENT",s.getId(),null,"Announcement published.");
    }
    @PreAuthorize("hasRole('ADMIN')") @Transactional
    public View archive(long actor,long id){
        admin(actor);var s=announcements.lockById(id).orElseThrow(EntityNotFoundException::new);
        if(s.getStatus()!=SystemAnnouncement.Status.ARCHIVED){s.archive();
            audit.record(actor,"ANNOUNCEMENT_ARCHIVED","ANNOUNCEMENT",id,null,"Announcement archived.");}
        return view(s);
    }
    // Called by the local scheduler, which rechecks the locked row before delivery.
    @Transactional public void process(long id){
        var s=announcements.lockById(id).orElseThrow(EntityNotFoundException::new);
        if(s.getExpiresAt()!=null && !s.getExpiresAt().isAfter(now()) &&
            (s.getStatus()==SystemAnnouncement.Status.PUBLISHED || s.getStatus()==SystemAnnouncement.Status.SCHEDULED)){
            s.archive();audit.record(s.getAuthor().getId(),"ANNOUNCEMENT_EXPIRED","ANNOUNCEMENT",id,null,"Announcement expired.");
        } else if(s.getStatus()==SystemAnnouncement.Status.SCHEDULED && s.getScheduledAt()!=null && !s.getScheduledAt().isAfter(now()))
            deliver(s,s.getAuthor().getId());
    }
    public java.util.List<Long> due(){return announcements.due(now(),PageRequest.of(0,20));}
}

