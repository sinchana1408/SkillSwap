package com.skillswap.service;
import com.skillswap.entity.*;
import com.skillswap.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
@Service
public class NotificationPublisher {
    private final NotificationRepository notifications; private final NotificationPreferencesService preferences;
    public NotificationPublisher(NotificationRepository n,NotificationPreferencesService p){notifications=n;preferences=p;}
    // Call within the transaction that owns the event. Dedupe keys remain after dismissal.
    @Transactional(propagation=Propagation.MANDATORY)
    public void publish(User user,String type,String title,String message,String resourceType,long resourceId,String event,
            ExchangeRequest exchange,LearningSession session){
        if(!preferences.enabled(user.getId(),type))return;
        String key=resourceType+":"+resourceId+":"+event;
        if(notifications.existsByUserIdAndDedupeKey(user.getId(),key))return;
        var n=new Notification(user,type,message,null);
        n.describe(title,resourceType,resourceId,key,exchange,session);
        notifications.save(n);
    }
    public void exchange(User u,ExchangeRequest e,String type,String message){
        publish(u,type,"Exchange update",message,"EXCHANGE",e.getId(),type,e,null);
    }
    public void session(User u,LearningSession s,String key,String type,String message){
        publish(u,type,"Learning session update",message,"SESSION",s.getId(),key,null,s);
    }
}
