package com.skillswap.service;

import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.exception.*;
import com.skillswap.mapping.DomainMapper;
import com.skillswap.repository.*;
import com.skillswap.util.CoordinationText;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.criteria.Predicate;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

@Service
public class ExchangeService {
    private final UserRepository users;
    private final SkillRepository catalog;
    private final UserSkillRepository skills;
    private final ExchangeRequestRepository exchanges;
    private final NotificationPublisher notifications;
    private final SafetyService safety;
    private final ExchangeTransitionPolicy policy;
    private final DomainMapper mapper;
    private final Clock clock;
    private final SessionService sessionService;

    public ExchangeService(UserRepository users, SkillRepository catalog, UserSkillRepository skills,
            ExchangeRequestRepository exchanges, NotificationPublisher notifications, SafetyService safety, ExchangeTransitionPolicy policy,
            DomainMapper mapper, Clock clock, SessionService sessionService) {
        this.users=users; this.catalog=catalog; this.skills=skills; this.exchanges=exchanges;
        this.notifications=notifications; this.safety=safety; this.policy=policy; this.mapper=mapper; this.clock=clock; this.sessionService=sessionService;
    }
    private LocalDateTime now() { return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC); }
    private User[] lockParticipants(long sender, long receiver) {
        if(sender==receiver) throw new InvalidRequestException("Choose another user.");
        long first=Math.min(sender,receiver), second=Math.max(sender,receiver);
        User a=users.lockById(first).orElseThrow(EntityNotFoundException::new);
        User b=users.lockById(second).orElseThrow(EntityNotFoundException::new);
        User from=sender==first?a:b, to=receiver==first?a:b;
        return new User[]{from,to};
    }
    private Skill[] validateSkills(long sender,long receiver,long offered,long requested) {
        Skill offer=catalog.findActive(offered).orElseThrow(()->new InvalidRequestException("Offered skill is unavailable."));
        Skill want=catalog.findActive(requested).orElseThrow(()->new InvalidRequestException("Requested skill is unavailable."));
        if(!skills.existsById(new UserSkillId(sender,offered,SkillType.TEACH))
            || !skills.existsById(new UserSkillId(receiver,requested,SkillType.TEACH)))
            throw new InvalidRequestException("Each participant must teach the skill they offer.");
        if(!skills.existsById(new UserSkillId(sender,requested,SkillType.LEARN))
            || !skills.existsById(new UserSkillId(receiver,offered,SkillType.LEARN)))
            throw new InvalidRequestException("Both participants must want to learn the other skill.");
        return new Skill[]{offer,want};
    }
    private void notify(User recipient, ExchangeRequest request, String type, String message) {
        notifications.exchange(recipient,request,type,message);
    }
    @Transactional
    public ExchangeRequestResponse create(long actor, ExchangeRequestCreate input) {
        if(input==null || input.receiverId()==null || input.offeredSkillId()==null || input.requestedSkillId()==null
                || input.receiverId()<=0 || input.offeredSkillId()<=0 || input.requestedSkillId()<=0
                || input.introduction()!=null && input.introduction().length()>1000)
            throw new InvalidRequestException("Invalid exchange request.");
        if(CoordinationText.containsContactOrLocation(input.introduction()))
            throw new InvalidRequestException("Keep contact details, locations and links out of the introduction.");
        long receiver=input.receiverId(), offered=input.offeredSkillId(), requested=input.requestedSkillId();
        User[] participants=lockParticipants(actor,receiver);
        safety.assertAllowed(actor,receiver);
        if(!participants[0].isActive()) throw new AuthException();
        if(!participants[1].isActive()) throw new InvalidRequestException("The other account is unavailable.");
        Skill[] pair=validateSkills(actor,receiver,offered,requested);
        String key=ExchangeRequest.activeKey(actor,receiver,offered,requested);
        if(exchanges.existsByActiveKey(key)) throw new ResourceConflictException("An equivalent exchange is already pending or active.");
        String intro=input.introduction()==null?null:input.introduction().strip();
        ExchangeRequest request=exchanges.saveAndFlush(new ExchangeRequest(participants[0],participants[1],pair[0],pair[1],
            intro==null || intro.isEmpty()?null:intro));
        notify(participants[1],request,"EXCHANGE_RECEIVED","You received a skill exchange request.");
        return mapper.toResponse(request);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ExchangeRequestResponse change(long actor,long id,ExchangeStatus next,String reason) {
        if(reason!=null && reason.length()>500) throw new InvalidRequestException("Cancellation reason is too long.");
        if(CoordinationText.containsContactOrLocation(reason))
            throw new InvalidRequestException("Keep contact details, locations and links out of the reason.");
        ExchangeRequest request=exchanges.lockById(id).orElseThrow(EntityNotFoundException::new);
        policy.check(request,actor,next);
        long sender=request.getSender().getId(), receiver=request.getReceiver().getId();
        if(next==ExchangeStatus.ACCEPTED) {
            User[] participants=lockParticipants(sender,receiver);
            safety.assertAllowed(sender,receiver);
            if(!participants[0].isActive() || !participants[1].isActive())
                throw new ResourceConflictException("An exchange participant is no longer active.");
            try {
                validateSkills(sender,receiver,request.getOfferedSkill().getId(),request.getRequestedSkill().getId());
            } catch(InvalidRequestException e) {
                throw new ResourceConflictException("The participants' skills have changed. The request cannot be accepted.");
            }
        }
        if(next==ExchangeStatus.CANCELLED && request.getStatus()==ExchangeStatus.ACCEPTED)
            sessionService.cancelForExchange(request,actor);
        request.transition(next,now(),reason==null || reason.isBlank()?null:reason.strip());
        exchanges.flush();
        if(next==ExchangeStatus.ACCEPTED) notify(request.getSender(),request,"EXCHANGE_ACCEPTED","Your exchange request was accepted.");
        else if(next==ExchangeStatus.REJECTED) notify(request.getSender(),request,"EXCHANGE_REJECTED","Your exchange request was rejected.");
        else if(next==ExchangeStatus.CANCELLED) notify(actor==sender?request.getReceiver():request.getSender(),
            request,"EXCHANGE_CANCELLED","Your exchange request was cancelled.");
        return mapper.toResponse(request);
    }
    private static void participant(ExchangeRequest request,long actor) {
        if(request.getSender().getId()!=actor && request.getReceiver().getId()!=actor) throw new EntityNotFoundException();
    }
    @Transactional(readOnly=true)
    public ExchangeRequestResponse detail(long actor,long id) {
        ExchangeRequest request=exchanges.detailed(id).orElseThrow(EntityNotFoundException::new);
        participant(request,actor);
        return mapper.toResponse(request);
    }
    @Transactional(readOnly=true)
    public PageResponse<ExchangeRequestResponse> list(long actor,String scope,ExchangeStatus status,String q,
            int page,int size,String sort,Sort.Direction direction) {
        if(!Set.of("createdAt","updatedAt").contains(sort)) throw new InvalidRequestException("Unsupported exchange sort.");
        Specification<ExchangeRequest> spec=(root,query,cb)->{
            var sender=root.join("sender"); var receiver=root.join("receiver");
            List<Predicate> filters=new ArrayList<>();
            filters.add(switch(scope) {
                case "incoming" -> cb.equal(receiver.get("id"),actor);
                case "outgoing" -> cb.equal(sender.get("id"),actor);
                default -> cb.or(cb.equal(sender.get("id"),actor),cb.equal(receiver.get("id"),actor));
            });
            if("active".equals(scope)) filters.add(cb.equal(root.get("status"),ExchangeStatus.ACCEPTED));
            if("history".equals(scope)) filters.add(root.get("status").in(ExchangeStatus.REJECTED,ExchangeStatus.CANCELLED,ExchangeStatus.COMPLETED));
            if(status!=null) filters.add(cb.equal(root.get("status"),status));
            if(q!=null && !q.isBlank()) {
                String term="%"+DiscoveryService.likeTerm(q)+"%";
                filters.add(cb.or(cb.like(cb.lower(sender.get("displayName")),term,'!'),
                    cb.like(cb.lower(receiver.get("displayName")),term,'!'),
                    cb.like(cb.lower(root.get("offeredSkillName")),term,'!'),
                    cb.like(cb.lower(root.get("requestedSkillName")),term,'!')));
            }
            return cb.and(filters.toArray(Predicate[]::new));
        };
        PageRequest pageable=new PageParameters(page,size,sort,direction).toPageRequest(Set.of("createdAt","updatedAt"));
        return PageResponse.from(exchanges.findAll(spec,pageable).map(mapper::toResponse));
    }
    @Transactional(readOnly=true)
    public ExchangeStatistics statistics(long actor) {
        long incoming=exchanges.countByReceiverIdAndStatus(actor,ExchangeStatus.PENDING);
        long outgoing=exchanges.countBySenderIdAndStatus(actor,ExchangeStatus.PENDING);
        Specification<ExchangeRequest> active=(r,q,cb)->cb.and(cb.equal(r.get("status"),ExchangeStatus.ACCEPTED),
            cb.or(cb.equal(r.get("sender").get("id"),actor),cb.equal(r.get("receiver").get("id"),actor)));
        long count=exchanges.count(active);
        var recent=list(actor,"all",null,null,0,5,"updatedAt",Sort.Direction.DESC).content();
        return new ExchangeStatistics(incoming,outgoing,count,recent);
    }
    @Transactional(readOnly=true)
    public List<ExchangeRelationship> relationships(long actor,Collection<Long> others) {
        if(others.isEmpty()) return List.of();
        return exchanges.activeRelationships(actor,others).stream().map(e->{
            boolean outgoing=e.getSender().getId()==actor;
            return new ExchangeRelationship(e.getId(),outgoing?e.getReceiver().getId():e.getSender().getId(),
                outgoing?e.getOfferedSkill().getId():e.getRequestedSkill().getId(),
                outgoing?e.getRequestedSkill().getId():e.getOfferedSkill().getId(),e.getStatus());
        }).toList();
    }
}

