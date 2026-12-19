package com.skillswap.service;
import com.skillswap.entity.*;
import com.skillswap.repository.*;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
@Service
public class SessionReminderWorker {
    private final LearningSessionRepository sessions; private final ExchangeRequestRepository exchanges;
    private final UserRepository users; private final NotificationPublisher notices; private final SafetyService safety; private final Clock clock;
    public SessionReminderWorker(LearningSessionRepository s,ExchangeRequestRepository e,UserRepository u,
            NotificationPublisher n,SafetyService safety,Clock c){sessions=s;exchanges=e;users=u;notices=n;this.safety=safety;clock=c;}
    public java.util.List<Long> candidates(){
        var now=LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC);
        return sessions.reminderCandidates(now,now.plusHours(24));
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void process(long id){
        Long eid=sessions.exchangeId(id).orElse(null);if(eid==null)return;
        var e=exchanges.lockById(eid).orElse(null);if(e==null)return;
        long a=e.getSender().getId(),b=e.getReceiver().getId();
        var first=users.lockById(Math.min(a,b)).orElseThrow();
        var second=users.lockById(Math.max(a,b)).orElseThrow();
        var s=sessions.lockById(id).orElse(null);
        if(s==null || !(s.getStatus()==SessionStatus.CONFIRMED ||
            s.getStatus()==SessionStatus.PROPOSED && s.getConfirmedAt()!=null) || !first.isActive() || !second.isActive() ||
            safety.excluded(a).contains(b))return;
        var now=LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC);
        if(!s.getStartsAt().isAfter(now) || s.getStartsAt().isAfter(now.plusHours(24)))return;
        String interval=!s.getStartsAt().isAfter(now.plusHours(1))?"1H":"24H";
        String event="REMINDER_"+interval+":"+s.getStartsAt();
        for(User u:new User[]{first,second})
            notices.session(u,s,event,"SESSION_REMINDER_"+interval,"A learning session is coming up.");
    }
}
