package com.skillswap.service;
import com.skillswap.entity.*;
import com.skillswap.dto.*;
import com.skillswap.repository.*;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class NotificationPreferencesService {
    private final NotificationPreferencesRepository prefs; private final UserRepository users;
    public NotificationPreferencesService(NotificationPreferencesRepository p,UserRepository u){prefs=p;users=u;}
    public NotificationPreferencesRequest values(long id){
        var p=prefs.findById(id).orElse(null);
        return p==null?new NotificationPreferencesRequest(true,true,true,true,false):
            new NotificationPreferencesRequest(p.isExchanges(),p.isSessions(),p.isReminders(),p.isReviews(),p.isAnnouncements());
    }
    @Transactional public NotificationPreferencesRequest update(long id,NotificationPreferencesRequest req){
        users.lockById(id).filter(User::isActive).orElseThrow(EntityNotFoundException::new);
        var p=prefs.findById(id).orElseGet(()->new NotificationPreferences(id));
        p.update(req.exchanges(),req.sessions(),req.reminders(),req.reviews(),req.announcements());prefs.save(p);
        return values(id);
    }
    public boolean enabled(long id,String type){
        var p=values(id);
        if(type.startsWith("SESSION_REMINDER"))return p.reminders();
        if(type.startsWith("SESSION_"))return p.sessions();
        if(type.startsWith("EXCHANGE_"))return p.exchanges();
        if(type.startsWith("REVIEW_"))return p.reviews();
        if(type.equals("SYSTEM_ANNOUNCEMENT"))return p.announcements();
        return true;
    }
}
