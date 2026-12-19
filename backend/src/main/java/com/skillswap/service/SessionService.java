package com.skillswap.service;

import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.exception.*;
import com.skillswap.mapping.DomainMapper;
import com.skillswap.matching.WeeklyInterval;
import com.skillswap.repository.*;
import com.skillswap.scheduling.*;
import com.skillswap.scheduling.SchedulingAvailability.Window;
import com.skillswap.scheduling.SessionTransitionPolicy.Action;
import com.skillswap.util.CoordinationText;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.criteria.Predicate;
import java.time.*;
import java.util.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class SessionService {
    private final UserRepository users;
    private final ExchangeRequestRepository exchanges;
    private final LearningSessionRepository sessions;
    private final SessionRescheduleRepository reschedules;
    private final AvailabilityRepository availability;
    private final NotificationPublisher notifications;
    private final SafetyService safety;
    private final SchedulingAvailability times;
    private final SchedulingSettings settings;
    private final SessionTransitionPolicy policy;
    private final DomainMapper mapper;
    private final Clock clock;
    public SessionService(UserRepository users,ExchangeRequestRepository exchanges,LearningSessionRepository sessions,
            SessionRescheduleRepository reschedules,AvailabilityRepository availability,NotificationPublisher notifications,SafetyService safety,
            SchedulingAvailability times,SchedulingSettings settings,SessionTransitionPolicy policy,DomainMapper mapper,Clock clock) {
        this.users=users; this.exchanges=exchanges; this.sessions=sessions; this.reschedules=reschedules;
        this.availability=availability; this.notifications=notifications; this.safety=safety; this.times=times; this.settings=settings;
        this.policy=policy; this.mapper=mapper; this.clock=clock;
    }
    private static LocalDateTime utc(Instant i) { return LocalDateTime.ofInstant(i,ZoneOffset.UTC); }
    private static Instant instant(LocalDateTime t) { return t==null?null:t.toInstant(ZoneOffset.UTC); }
    private LocalDateTime now() { return utc(clock.instant()); }
    private static long sender(ExchangeRequest e) { return e.getSender().getId(); }
    private static long receiver(ExchangeRequest e) { return e.getReceiver().getId(); }
    private static void participant(ExchangeRequest e,long actor) {
        if(sender(e)!=actor && receiver(e)!=actor) throw new EntityNotFoundException();
    }
    private static void accepted(ExchangeRequest e) {
        if(e.getStatus()!=ExchangeStatus.ACCEPTED) throw new ResourceConflictException("The exchange must be accepted.");
    }
    private record People(User sender,User receiver) {
        User other(long actor) { return sender.getId()==actor?receiver:sender; }
        User person(long id) { return sender.getId()==id?sender:receiver; }
        List<Long> ids() { return List.of(sender.getId(),receiver.getId()); }
    }
    // Every scheduling mutation takes the exchange lock, then user locks in ascending ID order.
    private People lockPeople(ExchangeRequest e,boolean requireActive) {
        long a=sender(e),b=receiver(e);
        User first=users.lockById(Math.min(a,b)).orElseThrow(EntityNotFoundException::new);
        User second=users.lockById(Math.max(a,b)).orElseThrow(EntityNotFoundException::new);
        People p=a<b?new People(first,second):new People(second,first);
        if(requireActive && (!p.sender().isActive() || !p.receiver().isActive()))
            throw new ResourceConflictException("An exchange participant is no longer active.");
        return p;
    }
    private ExchangeRequest lockExchange(long id,long actor) {
        ExchangeRequest e=exchanges.lockById(id).orElseThrow(EntityNotFoundException::new);
        participant(e,actor); return e;
    }
    private record Locked(ExchangeRequest exchange,People people,LearningSession session) {}
    private Locked lockSession(long id,long actor,boolean active) {
        long exchangeId=sessions.exchangeId(id).orElseThrow(EntityNotFoundException::new);
        ExchangeRequest e=lockExchange(exchangeId,actor);
        People people=lockPeople(e,active);
        LearningSession s=sessions.lockById(id).orElseThrow(EntityNotFoundException::new);
        if(s.getProposer()==null || s.getTeacher()==null || s.getLearner()==null)
            throw new ResourceConflictException("Legacy session metadata requires an audited migration before editing.");
        return new Locked(e,people,s);
    }
    private Map<Long,List<WeeklyInterval>> weekly(People p) {
        Map<Long,List<WeeklyInterval>> result=new HashMap<>();
        for(var row:availability.intervalsForUsers(p.ids()))
            result.computeIfAbsent(row.userId(),k->new ArrayList<>()).add(row.interval());
        return result;
    }
    private record Schedule(Instant start,Instant end,String zone,int minutes) {
        Window window() { return new Window(start,end); }
    }
    private Schedule schedule(LocalDateTime local,String offset,String zone,int minutes) {
        settings.duration(minutes);
        Instant start=times.resolve(local,zone,offset), end=start.plusSeconds(minutes*60L), current=clock.instant();
        if(!start.isAfter(current)) throw new InvalidRequestException("The session must start in the future.");
        if(end.isAfter(current.plus(Duration.ofDays(settings.horizonDays))))
            throw new InvalidRequestException("The session exceeds the scheduling horizon.");
        return new Schedule(start,end,zone,minutes);
    }
    private Schedule stored(LocalDateTime start,LocalDateTime end,String zone) {
        return new Schedule(instant(start),instant(end),zone,(int)Duration.between(start,end).toMinutes());
    }
    private boolean validate(People p,Schedule s,Long excluded,boolean acknowledged) {
        if(!s.start().isAfter(clock.instant())) throw new ResourceConflictException("The session start is no longer in the future.");
        if(sessions.conflicts(p.ids(),utc(s.start()),utc(s.end()),excluded==null?-1L:excluded)>0)
            throw new ResourceConflictException("A participant already has a conflicting confirmed session.");
        var weekly=weekly(p);
        boolean known=true;
        for(User u:List.of(p.sender(),p.receiver())) {
            var intervals=weekly.getOrDefault(u.getId(),List.of());
            if(intervals.isEmpty()) known=false;
            else if(!times.covers(intervals,u.getTimezone(),s.window()))
                throw new ResourceConflictException("The selected time is outside shared availability.");
        }
        if(!known && !acknowledged)
            throw new InvalidRequestException("Availability is unknown. Explicit acknowledgement is required.");
        return known;
    }
    private void notify(User recipient,LearningSession s,String key,String type,String text) {
        notifications.session(recipient,s,key,type,text);
    }
    private static ExchangeParticipant person(User u) {
        return u==null?null:new ExchangeParticipant(u.getId(),u.getDisplayName(),ProfileAssembler.initials(u.getDisplayName()));
    }
    private static RescheduleView rescheduleView(SessionReschedule r) {
        return new RescheduleView(r.getId(),r.getProposer().getId(),instant(r.getStartsAt()),instant(r.getEndsAt()),
            r.getTimezone(),r.getStatus(),instant(r.getCreatedAt()),instant(r.getDecidedAt()),
            instant(r.getPreviousStart()),instant(r.getPreviousEnd()),r.getPreviousTimezone());
    }
    private SessionView view(LearningSession s,List<SessionReschedule> history) {
        var h=history.stream().map(SessionService::rescheduleView).toList();
        var pending=h.stream().filter(r->r.status()==RescheduleStatus.PENDING).findFirst().orElse(null);
        return new SessionView(s.getId(),s.getExchange().getId(),person(s.getProposer()),person(s.getTeacher()),person(s.getLearner()),
            s.getSkill()==null?null:new ExchangeSkill(s.getSkill().getId(),s.getSkillName()),
            CoordinationText.safeForDisplay(s.getTitle()),CoordinationText.safeForDisplay(s.getObjectives()),
            instant(s.getStartsAt()),instant(s.getEndsAt()),s.getDurationMinutes(),s.getDisplayTimezone(),s.getStatus(),
            instant(s.getCreatedAt()),instant(s.getUpdatedAt()),instant(s.getConfirmedAt()),instant(s.getCancelledAt()),
            instant(s.getCompletedAt()),CoordinationText.safeForDisplay(s.getCancellationReason()),
            instant(s.getTeacherCompletedAt()),instant(s.getLearnerCompletedAt()),
            s.getVersion(),pending,h);
    }
    private List<SessionView> views(List<LearningSession> rows) {
        if(rows.isEmpty()) return List.of();
        Map<Long,List<SessionReschedule>> history=new HashMap<>();
        for(var r:reschedules.forSessions(rows.stream().map(LearningSession::getId).toList()))
            history.computeIfAbsent(r.getSession().getId(),k->new ArrayList<>()).add(r);
        return rows.stream().map(s->view(s,history.getOrDefault(s.getId(),List.of()))).toList();
    }
    private SessionView view(LearningSession s) {
        return views(List.of(s)).get(0);
    }
    private SessionReschedule pending(LearningSession s) { return reschedules.findByPendingSessionId(s.getId()).orElse(null); }
    private static void checkText(String title,String objectives) {
        if(title==null || title.isBlank() || title.length()>120 || objectives==null || objectives.isBlank() || objectives.length()>2000)
            throw new InvalidRequestException("A title and learning objectives within the documented limits are required.");
        if(CoordinationText.containsContactOrLocation(title) || CoordinationText.containsContactOrLocation(objectives))
            throw new InvalidRequestException("Keep contact details, locations and external links out of session descriptions.");
    }

    private static String fingerprint(SessionProposalRequest p) {
        try {
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            for(Object value:new Object[]{p.exchangeId(),p.teacherId(),p.learnerId(),p.skillId(),p.title().strip(),
                    p.objectives().strip(),p.localStart(),p.offset(),p.timezone(),p.durationMinutes(),
                    p.acknowledgeUnknownAvailability()}) {
                byte[] bytes=value==null?null:value.toString().getBytes(StandardCharsets.UTF_8);
                digest.update(ByteBuffer.allocate(4).putInt(bytes==null?-1:bytes.length).array());
                if(bytes!=null) digest.update(bytes);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch(NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static String proposalKey(String key) {
        if(key==null) return null;
        if(!key.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
            throw new InvalidRequestException("Idempotency-Key must be a UUID.");
        return key.toLowerCase(Locale.ROOT);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public SessionView propose(long actor,SessionProposalRequest input) { return propose(actor,input,null); }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public SessionView propose(long actor,SessionProposalRequest input,String suppliedKey) {
        checkText(input.title(),input.objectives());
        String key=proposalKey(suppliedKey),hash=fingerprint(input);
        ExchangeRequest e=lockExchange(input.exchangeId(),actor);
        People p=lockPeople(e,false);
        var previous=key==null?sessions.findByProposerIdAndProposalKeyIsNullAndProposalFingerprint(actor,hash)
            :sessions.findByProposerIdAndProposalKey(actor,key);
        if(previous.isPresent()) {
            if(!hash.equals(previous.get().getProposalFingerprint()))
                throw new ResourceConflictException("This idempotency key was used for a different proposal.");
            return view(previous.get());
        }
        accepted(e);
        if(!p.sender().isActive() || !p.receiver().isActive())
            throw new ResourceConflictException("An exchange participant is no longer active.");
        safety.assertAllowed(sender(e),receiver(e));
        long teacher,learner; String name; Skill skill;
        if(input.skillId().equals(e.getOfferedSkill().getId()) && input.teacherId()==sender(e)) {
            teacher=sender(e); learner=receiver(e); skill=e.getOfferedSkill(); name=e.getOfferedSkillName();
        } else if(input.skillId().equals(e.getRequestedSkill().getId()) && input.teacherId()==receiver(e)) {
            teacher=receiver(e); learner=sender(e); skill=e.getRequestedSkill(); name=e.getRequestedSkillName();
        } else throw new InvalidRequestException("The skill is not part of this exchange.");
        if(teacher!=input.teacherId() || learner!=input.learnerId())
            throw new InvalidRequestException("Teacher and learner must match the exchange skill direction.");
        Schedule s=schedule(input.localStart(),input.offset(),input.timezone(),input.durationMinutes());
        validate(p,s,null,input.acknowledgeUnknownAvailability());
        e.clearCompletionConfirmations();
        LearningSession result=new LearningSession(e,p.person(actor),p.person(teacher),p.person(learner),
            skill,name,input.title().strip(),input.objectives().strip(),utc(s.start()),utc(s.end()),s.minutes(),s.zone(),
            input.acknowledgeUnknownAvailability());
        result.identifyProposal(key,hash);
        result=sessions.saveAndFlush(result);
        notify(p.other(actor),result,"PROPOSED","SESSION_PROPOSED","A learning session was proposed.");
        return view(result);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public SessionView decide(long actor,long id,Action action,SessionDecisionRequest input) {
        Locked l=lockSession(id,actor,action==Action.CONFIRM);
        ExchangeRequest e=l.exchange(); People p=l.people(); LearningSession s=l.session();
        SessionReschedule r=pending(s);
        long proposer=r==null?s.getProposer().getId():r.getProposer().getId();
        policy.check(action,s.getStatus(),actor,proposer,r!=null);
        LocalDateTime now=now();
        boolean ack=input!=null && input.acknowledgeUnknownAvailability();
        String reason=input==null?null:input.reason();
        if(reason!=null && reason.length()>500) throw new InvalidRequestException("Cancellation reason is too long.");
        if(CoordinationText.containsContactOrLocation(reason))
            throw new InvalidRequestException("Keep contact details, locations and links out of the reason.");
        switch(action) {
        case CONFIRM -> {
            accepted(e);
            safety.assertAllowed(sender(e),receiver(e));
            Schedule candidate=r==null?stored(s.getStartsAt(),s.getEndsAt(),s.getDisplayTimezone())
                :stored(r.getStartsAt(),r.getEndsAt(),r.getTimezone());
            boolean proposerAck=r==null?s.isAvailabilityAcknowledged():r.isAvailabilityAcknowledged();
            validate(p,candidate,s.getId(),ack && proposerAck);
            if(r==null) {
                s.confirm(now);
                notify(p.other(actor),s,"CONFIRMED","SESSION_CONFIRMED","Your learning session was confirmed.");
            } else {
                r.decide(RescheduleStatus.ACCEPTED,now);
                s.replaceSchedule(utc(candidate.start()),utc(candidate.end()),candidate.minutes(),candidate.zone(),now);
                notify(p.other(actor),s,"RESCHEDULE_CONFIRMED:"+r.getId(),"SESSION_RESCHEDULE_CONFIRMED","Your replacement time was confirmed.");
            }
        }
        case DECLINE -> {
            if(r==null) {
                s.decline(); notify(p.other(actor),s,"DECLINED","SESSION_DECLINED","Your learning session proposal was declined.");
            } else {
                r.decide(RescheduleStatus.DECLINED,now); s.restoreConfirmed();
                notify(p.other(actor),s,"RESCHEDULE_DECLINED:"+r.getId(),"SESSION_RESCHEDULE_DECLINED","Your replacement time was declined.");
            }
        }
        case CANCEL -> {
            if(r!=null && actor==proposer) {
                r.decide(RescheduleStatus.CANCELLED,now); s.restoreConfirmed();
                notify(p.other(actor),s,"RESCHEDULE_CANCELLED:"+r.getId(),"SESSION_RESCHEDULE_CANCELLED","A replacement time was withdrawn.");
            } else {
                if(r!=null) r.decide(RescheduleStatus.CANCELLED,now);
                s.cancel(now,reason==null || reason.isBlank()?null:reason.strip());
                notify(p.other(actor),s,"CANCELLED","SESSION_CANCELLED","A learning session was cancelled.");
            }
        }
        case COMPLETE -> {
            if(s.getStatus()==SessionStatus.COMPLETED) return view(s);
            if(now.isBefore(s.getEndsAt())) throw new ResourceConflictException("Completion is available after the scheduled end.");
            if(s.confirmCompletion(actor,now)) {
                notify(p.sender(),s,"COMPLETED","SESSION_COMPLETED","A learning session was completed.");
                notify(p.receiver(),s,"COMPLETED","SESSION_COMPLETED","A learning session was completed.");
                if(!safety.excluded(sender(e)).contains(receiver(e))) {
                    notifications.publish(p.sender(),"REVIEW_REMINDER","Review available","You can review this completed session.","SESSION",s.getId(),"REVIEW_REMINDER",null,s);
                    notifications.publish(p.receiver(),"REVIEW_REMINDER","Review available","You can review this completed session.","SESSION",s.getId(),"REVIEW_REMINDER",null,s);
                }
            }
        }
        default -> throw new IllegalArgumentException("Unsupported action");
        }
        sessions.flush();
        return view(s);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public SessionView reschedule(long actor,long id,SessionTimeRequest input) {
        Locked l=lockSession(id,actor,true); accepted(l.exchange());
        safety.assertAllowed(sender(l.exchange()),receiver(l.exchange()));
        LearningSession s=l.session(); People p=l.people();
        policy.check(Action.RESCHEDULE,s.getStatus(),actor,s.getProposer().getId(),false);
        if(pending(s)!=null) throw new ResourceConflictException("A replacement is already pending.");
        Schedule candidate=schedule(input.localStart(),input.offset(),input.timezone(),input.durationMinutes());
        validate(p,candidate,s.getId(),input.acknowledgeUnknownAvailability());
        SessionReschedule r=reschedules.saveAndFlush(new SessionReschedule(s,p.person(actor),utc(candidate.start()),
            utc(candidate.end()),candidate.zone(),input.acknowledgeUnknownAvailability()));
        s.proposeReschedule(); l.exchange().clearCompletionConfirmations();
        notify(p.other(actor),s,"RESCHEDULE_PROPOSED:"+r.getId(),"SESSION_RESCHEDULE_PROPOSED","A replacement session time was proposed.");
        sessions.flush(); return view(s);
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public void cancelForExchange(ExchangeRequest e,long actor) {
        People p=lockPeople(e,false); LocalDateTime now=now();
        for(LearningSession s:sessions.findByExchangeIdOrderByStartsAtAscIdAsc(e.getId())) {
            if(s.getStatus()!=SessionStatus.PROPOSED && s.getStatus()!=SessionStatus.CONFIRMED) continue;
            SessionReschedule r=pending(s);
            if(r!=null) r.decide(RescheduleStatus.CANCELLED,now);
            s.cancel(now,"Exchange cancelled");
            notify(p.other(actor),s,"CANCELLED","SESSION_CANCELLED","A learning session was cancelled with its exchange.");
        }
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ExchangeRequestResponse completeExchange(long actor,long id) {
        ExchangeRequest e=lockExchange(id,actor);
        if(e.getStatus()==ExchangeStatus.COMPLETED) return mapper.toResponse(e);
        accepted(e); People p=lockPeople(e,true);
        if(sessions.countByExchangeIdAndStatusIn(id,List.of(SessionStatus.PROPOSED,SessionStatus.CONFIRMED))>0)
            throw new ResourceConflictException("Resolve all proposed and confirmed sessions first.");
        if(sessions.countByExchangeIdAndStatusAndTeacherIdAndLearnerId(id,SessionStatus.COMPLETED,sender(e),receiver(e))==0
            || sessions.countByExchangeIdAndStatusAndTeacherIdAndLearnerId(id,SessionStatus.COMPLETED,receiver(e),sender(e))==0)
            throw new ResourceConflictException("Complete at least one session in each exchange direction.");
        if(e.confirmCompletion(actor,now())) {
            e.transition(ExchangeStatus.COMPLETED,now(),null);
            notifications.exchange(p.other(actor),e,"EXCHANGE_COMPLETED","Your skill exchange was completed.");
        }
        exchanges.flush(); return mapper.toResponse(e);
    }

    @Transactional(readOnly=true)
    public AvailableSlots slots(long actor,long exchangeId,int minutes,String zone,Long exclude) {
        ExchangeRequest e=exchanges.detailed(exchangeId).orElseThrow(EntityNotFoundException::new);
        participant(e,actor); accepted(e); settings.duration(minutes);
        safety.assertAllowed(sender(e),receiver(e));
        User a=e.getSender(),b=e.getReceiver();
        if(!a.isActive() || !b.isActive()) throw new ResourceConflictException("An exchange participant is inactive.");
        if(zone==null || zone.isBlank()) zone=(a.getId()==actor?a:b).getTimezone();
        ZoneId display=times.zone(zone);
        if(exclude!=null && !sessions.exchangeId(exclude).filter(x->x==exchangeId).isPresent()) throw new EntityNotFoundException();
        People p=new People(a,b); var w=weekly(p);
        Instant start=clock.instant(),end=start.plus(Duration.ofDays(settings.horizonDays));
        var aw=w.getOrDefault(a.getId(),List.of()); var bw=w.getOrDefault(b.getId(),List.of());
        if(aw.isEmpty() || bw.isEmpty()) return new AvailableSlots(false,zone,start,end,List.of());
        var shared=times.intersect(times.expand(aw,a.getTimezone(),start,end),times.expand(bw,b.getTimezone(),start,end));
        var reserved=sessions.reserved(p.ids(),utc(start),utc(end)).stream().filter(s->exclude==null || !s.getId().equals(exclude))
            .map(s->new Window(instant(s.getStartsAt()),instant(s.getEndsAt()))).toList();
        var slots=times.slots(shared,reserved,minutes,settings.stepMinutes).stream().filter(s->s.start().isAfter(start))
            .map(s->new AvailableSlots.Slot(s.start(),s.end(),s.start().atZone(display).toLocalDateTime(),
                s.start().atZone(display).getOffset().toString())).toList();
        return new AvailableSlots(true,zone,start,end,slots);
    }
    @Transactional(readOnly=true)
    public SessionView detail(long actor,long id) {
        LearningSession s=sessions.findById(id).orElseThrow(EntityNotFoundException::new);
        participant(s.getExchange(),actor); return view(s);
    }
    private Specification<LearningSession> scope(long actor,String scope,SessionStatus status,Long exchangeId,Instant from,Instant to) {
        return (root,query,cb)->{
            var e=root.join("exchange");
            List<Predicate> p=new ArrayList<>();
            p.add(cb.or(cb.equal(e.get("sender").get("id"),actor),cb.equal(e.get("receiver").get("id"),actor)));
            if(exchangeId!=null) p.add(cb.equal(e.get("id"),exchangeId));
            if(status!=null) p.add(cb.equal(root.get("status"),status));
            if("history".equals(scope)) p.add(root.get("status").in(SessionStatus.DECLINED,SessionStatus.CANCELLED,SessionStatus.COMPLETED));
            if("upcoming".equals(scope)) {
                var sub=query.subquery(Long.class); var r=sub.from(SessionReschedule.class);
                sub.select(r.get("id")).where(cb.equal(r.get("pendingSessionId"),root.get("id")));
                p.add(cb.or(cb.equal(root.get("status"),SessionStatus.CONFIRMED),
                    cb.and(cb.equal(root.get("status"),SessionStatus.PROPOSED),cb.exists(sub))));
                p.add(cb.greaterThanOrEqualTo(root.get("startsAt"),now()));
            }
            if(from!=null) p.add(cb.greaterThan(root.get("endsAt"),utc(from)));
            if(to!=null) p.add(cb.lessThan(root.get("startsAt"),utc(to)));
            return cb.and(p.toArray(Predicate[]::new));
        };
    }
    @Transactional(readOnly=true)
    public PageResponse<SessionView> list(long actor,String scope,SessionStatus status,Long exchangeId,Instant from,Instant to,
            int page,int size,String sort,Sort.Direction direction) {
        if(from!=null && to!=null && !from.isBefore(to)) throw new InvalidRequestException("Invalid date range.");
        var pageable=new PageParameters(page,size,sort,direction).toPageRequest(Set.of("startsAt","createdAt","updatedAt"));
        var result=sessions.findAll(scope(actor,scope,status,exchangeId,from,to),pageable);
        return new PageResponse<>(views(result.getContent()),result.getNumber(),result.getSize(),result.getTotalElements(),result.getTotalPages());
    }
    @Transactional(readOnly=true)
    public PageResponse<SessionView> exchangeSessions(long actor,long id,int page,int size) {
        ExchangeRequest e=exchanges.detailed(id).orElseThrow(EntityNotFoundException::new);
        participant(e,actor);
        return list(actor,"all",null,id,null,null,page,size,"startsAt",Sort.Direction.ASC);
    }
    @Transactional(readOnly=true)
    public SessionStatistics statistics(long actor) {
        long upcoming=sessions.count(scope(actor,"upcoming",null,null,null,null));
        long pending=sessions.count(scope(actor,"all",SessionStatus.PROPOSED,null,null,null));
        long completed=sessions.count(scope(actor,"all",SessionStatus.COMPLETED,null,null,null));
        var next=list(actor,"upcoming",null,null,null,null,0,1,"startsAt",Sort.Direction.ASC).content();
        var recent=list(actor,"all",null,null,null,null,0,5,"updatedAt",Sort.Direction.DESC).content();
        return new SessionStatistics(upcoming,pending,completed,next.isEmpty()?null:next.get(0),recent);
    }
}

