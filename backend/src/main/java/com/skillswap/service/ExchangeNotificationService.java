package com.skillswap.service;
import com.skillswap.dto.*;
import com.skillswap.mapping.DomainMapper;
import com.skillswap.repository.NotificationRepository;
import jakarta.persistence.EntityNotFoundException;
import java.time.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class ExchangeNotificationService {
    private final NotificationRepository notifications; private final DomainMapper mapper; private final Clock clock;
    public ExchangeNotificationService(NotificationRepository n,DomainMapper m,Clock c){notifications=n;mapper=m;clock=c;}
    private LocalDateTime now(){return LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC);}
    @Transactional(readOnly=true) public PageResponse<NotificationResponse> mine(long id,int p,int n){return mine(id,p,n,null,null);}
    @Transactional(readOnly=true) public PageResponse<NotificationResponse> mine(long id,int p,int n,String type,Boolean read){
        return PageResponse.from(notifications.inbox(id,type,read,PageRequest.of(p,n,Sort.by(Sort.Direction.DESC,"createdAt","id"))).map(mapper::toResponse));
    }
    @Transactional(readOnly=true) public NotificationResponse detail(long id,long n){
        return notifications.findByIdAndUserId(n,id).filter(x->x.getDismissedAt()==null).map(mapper::toResponse).orElseThrow(EntityNotFoundException::new);
    }
    @Transactional(readOnly=true) public long unread(long id){return notifications.countByUserIdAndReadAtIsNullAndDismissedAtIsNull(id);}
    @Transactional public NotificationResponse read(long id,long n){
        var x=notifications.lockOwned(n,id).orElseThrow(EntityNotFoundException::new);
        if(x.getReadAt()==null)x.markRead(now());return mapper.toResponse(x);
    }
    @Transactional public void readAll(long id){notifications.readAll(id,now());}
    @Transactional public void dismiss(long id,long n){notifications.lockOwned(n,id).orElseThrow(EntityNotFoundException::new).dismiss(now());}
}
