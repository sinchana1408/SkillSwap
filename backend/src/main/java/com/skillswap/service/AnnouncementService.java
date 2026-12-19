package com.skillswap.service;
import com.skillswap.dto.AnnouncementRequest;
import com.skillswap.entity.*;
import com.skillswap.exception.ResourceConflictException;
import com.skillswap.repository.*;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnnouncementService {
    private final UserRepository users; private final SystemAnnouncementRepository announcements;
    private final NotificationPublisher publisher;
    private final AdminAuditService audit;
    public AnnouncementService(UserRepository u,SystemAnnouncementRepository a,NotificationPublisher p,AdminAuditService audit){
        users=u;announcements=a;publisher=p;this.audit=audit;
    }
    @Transactional public long publish(long actor,AnnouncementRequest request){
        var author=users.lockById(actor).filter(User::isActive).orElseThrow(EntityNotFoundException::new);
        if(author.getRole().getName()!=UserRole.ADMIN)throw new AccessDeniedException("Administrator access required.");
        if(request.kind()==SystemAnnouncement.Kind.CUSTOM)throw new com.skillswap.exception.InvalidRequestException("Select a predefined announcement.");
        String key=request.requestKey().toString();
        var previous=announcements.findByAuthorIdAndRequestKey(actor,key);
        if(previous.isPresent()){
            if(previous.get().getKind()!=request.kind())throw new ResourceConflictException("Announcement key already used.");
            return previous.get().getId();
        }
        var announcement=announcements.saveAndFlush(new SystemAnnouncement(author,key,request.kind()));
        int page=0; boolean more;
        do {
            var batch=users.findByActiveTrueOrderByIdAsc(PageRequest.of(page++,100));
            for(var user:batch)publisher.publish(user,"SYSTEM_ANNOUNCEMENT",request.kind().title(),request.kind().message(),
                "SYSTEM",announcement.getId(),"ANNOUNCEMENT",null,null);
            more=batch.hasNext();
        } while(more);
        audit.record(actor,"ANNOUNCEMENT_PUBLISHED","ANNOUNCEMENT",announcement.getId(),null,"Predefined announcement published.");
        return announcement.getId();
    }
}
