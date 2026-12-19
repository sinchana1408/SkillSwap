package com.skillswap.service;
import com.skillswap.entity.*;
import com.skillswap.dto.*;
import com.skillswap.repository.*;
import com.skillswap.exception.*;
import jakarta.persistence.EntityNotFoundException;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
@Service
public class SafetyService {
    private final UserRepository users; private final UserBlockRepository blocks;
    private final SafetyReportRepository reports; private final ReviewRepository reviews; private final ExchangeRequestRepository exchanges;
    public SafetyService(UserRepository u,UserBlockRepository b,SafetyReportRepository r,ReviewRepository v,ExchangeRequestRepository e){
        users=u;blocks=b;reports=r;reviews=v;exchanges=e;
    }
    public Set<Long> excluded(long id) {var result=new HashSet<>(blocks.related(id));result.add(-1L);return result;}
    public void assertAllowed(long a,long b) {if(a!=b && blocks.existsByBlockerIdAndBlockedId(a,b) || a!=b && blocks.existsByBlockerIdAndBlockedId(b,a))
        throw new EntityNotFoundException();}
    private User[] lock(long a,long b) {
        if(a==b)throw new InvalidRequestException("Choose another user.");
        User first=users.lockById(Math.min(a,b)).orElseThrow(EntityNotFoundException::new);
        User second=users.lockById(Math.max(a,b)).orElseThrow(EntityNotFoundException::new);
        return a<b?new User[]{first,second}:new User[]{second,first};
    }
    @Transactional public void block(long actor,long other){
        var p=lock(actor,other);
        if(!p[1].isActive())throw new EntityNotFoundException();
        if(!blocks.existsByBlockerIdAndBlockedId(actor,other))blocks.save(new UserBlock(p[0],p[1]));
    }
    @Transactional public void unblock(long actor,long other){
        lock(actor,other);
        blocks.findByBlockerIdAndBlockedId(actor,other).ifPresent(blocks::delete);
    }
    @Transactional(readOnly=true) public List<ExchangeParticipant> blocked(long actor){
        return blocks.findByBlockerIdOrderByCreatedAtDesc(actor).stream().map(b->{
            User u=b.getBlocked();return new ExchangeParticipant(u.getId(),u.getDisplayName(),ProfileAssembler.initials(u.getDisplayName()));
        }).toList();
    }
    @Transactional public void report(long actor,SafetyReportRequest req){
        User reporter=users.lockById(actor).filter(User::isActive).orElseThrow(EntityNotFoundException::new);
        if(req.reason()==SafetyReport.Reason.USER_CONDUCT && req.target()!=SafetyReport.Target.USER ||
           req.reason()==SafetyReport.Reason.INAPPROPRIATE_REVIEW && req.target()!=SafetyReport.Target.REVIEW ||
           req.reason()==SafetyReport.Reason.INAPPROPRIATE_EXCHANGE && req.target()!=SafetyReport.Target.EXCHANGE)
            throw new InvalidRequestException("Choose a reason for this resource type.");
        switch(req.target()){
            case USER -> {if(req.targetId()==actor)throw new InvalidRequestException("Cannot report yourself.");
                users.findById(req.targetId()).filter(User::isActive).orElseThrow(EntityNotFoundException::new);}
            case REVIEW -> {Review r=reviews.findById(req.targetId()).orElseThrow(EntityNotFoundException::new);
                if(r.getStatus()!=ReviewStatus.PUBLISHED || r.getAuthor().getId()==actor)throw new EntityNotFoundException();}
            case EXCHANGE -> {ExchangeRequest e=exchanges.findById(req.targetId()).orElseThrow(EntityNotFoundException::new);
                if(e.getSender().getId()!=actor && e.getReceiver().getId()!=actor)throw new EntityNotFoundException();}
        }
        if(!reports.existsByReporterIdAndTargetAndTargetId(actor,req.target(),req.targetId()))
            reports.save(new SafetyReport(reporter,req.target(),req.targetId(),req.reason()));
    }
}
