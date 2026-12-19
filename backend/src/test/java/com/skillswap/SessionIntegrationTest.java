package com.skillswap;

import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.exception.*;
import com.skillswap.repository.*;
import com.skillswap.service.*;
import com.skillswap.scheduling.SessionTransitionPolicy.Action;
import jakarta.persistence.EntityNotFoundException;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Import(SchedulingClockTestConfig.class)
class SessionIntegrationTest {
    @Autowired SessionService service;
    @Autowired ExchangeService exchangeService;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired CategoryRepository categories;
    @Autowired SkillRepository catalog;
    @Autowired UserSkillRepository skills;
    @Autowired AvailabilityRepository availability;
    @Autowired LearningSessionRepository sessions;
    @Autowired SessionRescheduleRepository reschedules;
    @Autowired NotificationRepository notifications;
    @Autowired ExchangeNotificationService notices;
    @Autowired MutableSchedulingClock clock;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired TransactionTemplate tx;

    static final Instant BASE=Instant.parse("2030-01-07T08:00:00Z");
    @BeforeEach void resetClock() { clock.set(BASE); }
    String suffix() { return UUID.randomUUID().toString().replace("-","").substring(0,10); }
    User user() {
        String s=suffix();
        return users.saveAndFlush(new User(s+"@example.test","u_"+s,"!disabled-test!","Fictional "+s,null,"UTC",
            roles.findById(UserRole.USER).orElseThrow()));
    }
    Skill skill(String name) { return catalog.saveAndFlush(new Skill(name+" "+suffix(),categories.findByActiveTrueOrderByNameAsc().get(0))); }
    void assign(User u,Skill s,SkillType type) {
        var us=new UserSkill(u,s,type,2);
        us.update(Proficiency.fromValue(2),type==SkillType.TEACH?"Example":null,null,
            type==SkillType.LEARN?Proficiency.fromValue(3):null,type==SkillType.LEARN?"Practice":null);
        skills.saveAndFlush(us);
    }
    void slot(User u,DayOfWeek day,int start,int end) {
        availability.saveAndFlush(new Availability(u,day,LocalTime.of(start,0),LocalTime.of(end,0)));
    }
    record F(User a,User b,User c,Skill java,Skill python,ExchangeRequestResponse exchange) {}
    F fixture() {
        User a=user(),b=user(),c=user(); Skill java=skill("Java"),python=skill("Python");
        assign(a,java,SkillType.TEACH); assign(a,python,SkillType.LEARN);
        assign(b,python,SkillType.TEACH); assign(b,java,SkillType.LEARN);
        assign(c,python,SkillType.TEACH); assign(c,java,SkillType.LEARN);
        for(User u:List.of(a,b,c)) {
            slot(u,DayOfWeek.MONDAY,u==a?9:10,u==a?12:13);
            slot(u,DayOfWeek.TUESDAY,9,12);
        }
        var e=exchangeService.create(a.getId(),new ExchangeRequestCreate(b.getId(),java.getId(),python.getId(),null));
        e=exchangeService.change(b.getId(),e.id(),ExchangeStatus.ACCEPTED,null);
        return new F(a,b,c,java,python,e);
    }
    SessionProposalRequest proposal(F f,boolean reverse,String local,int duration,boolean ack) {
        return new SessionProposalRequest(f.exchange.id(),reverse?f.b.getId():f.a.getId(),reverse?f.a.getId():f.b.getId(),
            reverse?f.python.getId():f.java.getId(),"Fictional lesson","Practice concepts",LocalDateTime.parse(local),
            null,"UTC",duration,ack);
    }
    SessionView propose(F f,boolean reverse,String local,int duration) {
        return service.propose(f.a.getId(),proposal(f,reverse,local,duration,false));
    }
    SessionView decide(User u,long id,Action action) { return service.decide(u.getId(),id,action,null); }
    SessionTimeRequest time(String local,int duration,boolean ack) {
        return new SessionTimeRequest(LocalDateTime.parse(local),null,"UTC",duration,ack);
    }
    RequestPostProcessor auth(User u) {
        return jwt().jwt(j->j.subject(u.getId().toString())).authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }
    @Test void validationAndSharedSlots() {
        F f=fixture();
        var slots=service.slots(f.a.getId(),f.exchange.id(),60,"UTC",null);
        assertTrue(slots.availabilityKnown());
        assertEquals(Instant.parse("2030-01-07T10:00:00Z"),slots.slots().get(0).startsAt());
        assertTrue(slots.slots().stream().noneMatch(s->s.startsAt().isBefore(BASE)));
        assertThrows(EntityNotFoundException.class,()->service.slots(f.c.getId(),f.exchange.id(),60,"UTC",null));
        assertThrows(EntityNotFoundException.class,()->service.propose(f.c.getId(),proposal(f,false,"2030-01-07T10:00",60,false)));
        var p=proposal(f,false,"2030-01-07T10:00",60,false);
        assertThrows(InvalidRequestException.class,()->service.propose(f.a.getId(),new SessionProposalRequest(p.exchangeId(),
            f.b.getId(),f.a.getId(),p.skillId(),p.title(),p.objectives(),p.localStart(),null,"UTC",60,false)));
        assertThrows(InvalidRequestException.class,()->service.propose(f.a.getId(),proposal(f,false,"2030-01-07T07:00",60,false)));
        assertThrows(InvalidRequestException.class,()->service.propose(f.a.getId(),proposal(f,false,"2030-01-07T10:00",10,false)));
        assertThrows(InvalidRequestException.class,()->service.propose(f.a.getId(),new SessionProposalRequest(p.exchangeId(),
            p.teacherId(),p.learnerId(),p.skillId(),p.title(),p.objectives(),p.localStart(),null,"Invalid/Zone",60,false)));
        assertThrows(ResourceConflictException.class,()->propose(f,false,"2030-01-07T09:00",60));
        assertThrows(InvalidRequestException.class,()->service.propose(f.a.getId(),new SessionProposalRequest(p.exchangeId(),
            p.teacherId(),p.learnerId(),p.skillId(),"Contact test@example.test",p.objectives(),p.localStart(),null,"UTC",60,false)));
        assertThrows(InvalidRequestException.class,()->service.propose(f.a.getId(),new SessionProposalRequest(p.exchangeId(),
            p.teacherId(),p.learnerId(),p.skillId(),p.title(),"Meet at the library",p.localStart(),null,"UTC",60,false)));
        assertThrows(InvalidRequestException.class,()->exchangeService.create(f.a.getId(),
            new ExchangeRequestCreate(f.b.getId(),f.java.getId(),f.python.getId(),"Meet at the library")));
        f.b.setActive(false);users.saveAndFlush(f.b);
        assertThrows(ResourceConflictException.class,()->propose(f,false,"2030-01-07T10:00",60));
        f.b.setActive(true);users.saveAndFlush(f.b);
        var pending=exchangeService.create(f.a.getId(),new ExchangeRequestCreate(f.c.getId(),f.java.getId(),f.python.getId(),null));
        var invalid=new SessionProposalRequest(pending.id(),f.a.getId(),f.c.getId(),f.java.getId(),"Title","Objectives",
            p.localStart(),null,"UTC",60,false);
        assertThrows(ResourceConflictException.class,()->service.propose(f.a.getId(),invalid));
    }
    @Test void unknownAvailabilityNeedsBothAcknowledgements() {
        F f=fixture();
        availability.deleteAll(availability.findByUserIdOrderByDayOfWeekAscStartTimeAsc(f.b.getId()));
        assertFalse(service.slots(f.a.getId(),f.exchange.id(),60,"UTC",null).availabilityKnown());
        assertThrows(InvalidRequestException.class,()->propose(f,false,"2030-01-07T10:00",60));
        var s=service.propose(f.a.getId(),proposal(f,false,"2030-01-07T10:00",60,true));
        assertThrows(InvalidRequestException.class,()->decide(f.b,s.id(),Action.CONFIRM));
        assertEquals(SessionStatus.CONFIRMED,service.decide(f.b.getId(),s.id(),Action.CONFIRM,
            new SessionDecisionRequest(true,null)).status());
    }
    @Test void lifecycleConflictsAdjacencyAndAuthorization() throws Exception {
        F f=fixture();
        var first=propose(f,false,"2030-01-07T10:00",60);
        var overlapping=propose(f,true,"2030-01-07T10:30",60);
        var adjacent=propose(f,true,"2030-01-07T11:00",60);
        assertEquals(SessionStatus.PROPOSED,first.status());
        assertThrows(AccessDeniedException.class,()->decide(f.a,first.id(),Action.CONFIRM));
        assertThrows(EntityNotFoundException.class,()->service.detail(f.c.getId(),first.id()));
        assertThrows(EntityNotFoundException.class,()->decide(f.c,first.id(),Action.CANCEL));
        mvc.perform(get("/api/sessions/"+first.id()).with(auth(f.c))).andExpect(status().isNotFound());
        mvc.perform(get("/api/sessions/"+first.id()).with(auth(f.a))).andExpect(status().isOk())
            .andExpect(jsonPath("$.teacher.email").doesNotExist()).andExpect(jsonPath("$.objectives").value("Practice concepts"));
        mvc.perform(get("/api/sessions")).andExpect(status().isUnauthorized());
        assertEquals(SessionStatus.CONFIRMED,decide(f.b,first.id(),Action.CONFIRM).status());
        assertThrows(ResourceConflictException.class,()->decide(f.b,overlapping.id(),Action.CONFIRM));
        assertEquals(SessionStatus.CONFIRMED,decide(f.b,adjacent.id(),Action.CONFIRM).status());
        assertThrows(ResourceConflictException.class,()->propose(f,false,"2030-01-07T10:45",15));
        assertEquals(SessionStatus.DECLINED,decide(f.b,overlapping.id(),Action.DECLINE).status());
        assertThrows(ResourceConflictException.class,()->decide(f.a,overlapping.id(),Action.CANCEL));
        assertThrows(ResourceConflictException.class,()->decide(f.a,first.id(),Action.COMPLETE));
        assertEquals(SessionStatus.CANCELLED,service.decide(f.a.getId(),adjacent.id(),Action.CANCEL,
            new SessionDecisionRequest(false,"Changed plans")).status());
        assertThrows(InvalidRequestException.class,()->exchangeService.change(f.a.getId(),f.exchange.id(),
            ExchangeStatus.CANCELLED,"Call +1 202 555 0147"));
        assertEquals(1,service.statistics(f.a.getId()).upcomingConfirmed());
        var event=notices.mine(f.b.getId(),0,100).content().stream().filter(n->Objects.equals(n.sessionId(),first.id())).findFirst().orElseThrow();
        assertThrows(EntityNotFoundException.class,()->notices.detail(f.c.getId(),event.id()));
        mvc.perform(get("/api/notifications/"+event.id()).with(auth(f.c))).andExpect(status().isNotFound());
    }
    @Test void reschedulePreservesReservationAndHistory() {
        F f=fixture();
        var s=propose(f,false,"2030-01-07T10:00",60); decide(f.b,s.id(),Action.CONFIRM);
        var pending=service.reschedule(f.a.getId(),s.id(),time("2030-01-08T10:00",60,false));
        assertEquals(SessionStatus.PROPOSED,pending.status()); assertNotNull(pending.pendingReschedule());
        assertEquals(s.startsAt(),pending.startsAt());
        assertThrows(ResourceConflictException.class,()->propose(f,false,"2030-01-07T10:30",30));
        assertThrows(AccessDeniedException.class,()->decide(f.a,s.id(),Action.CONFIRM));
        var approved=decide(f.b,s.id(),Action.CONFIRM);
        assertEquals(Instant.parse("2030-01-08T10:00:00Z"),approved.startsAt());
        assertEquals(RescheduleStatus.ACCEPTED,approved.rescheduleHistory().get(0).status());
        assertEquals(s.startsAt(),approved.rescheduleHistory().get(0).previousStart());
        service.reschedule(f.b.getId(),s.id(),time("2030-01-08T11:00",60,false));
        var declined=decide(f.a,s.id(),Action.DECLINE);
        assertEquals(approved.startsAt(),declined.startsAt()); assertEquals(SessionStatus.CONFIRMED,declined.status());
        service.reschedule(f.b.getId(),s.id(),time("2030-01-08T11:00",60,false));
        var withdrawn=decide(f.b,s.id(),Action.CANCEL);
        assertEquals(SessionStatus.CONFIRMED,withdrawn.status());
        assertEquals(RescheduleStatus.CANCELLED,withdrawn.rescheduleHistory().get(2).status());
    }
    @Test void rescheduleRechecksConflictsAtApproval() {
        F f=fixture();
        var first=propose(f,false,"2030-01-07T10:00",30); decide(f.b,first.id(),Action.CONFIRM);
        service.reschedule(f.a.getId(),first.id(),time("2030-01-08T10:00",60,false));
        var other=propose(f,true,"2030-01-08T10:30",30); decide(f.b,other.id(),Action.CONFIRM);
        assertThrows(ResourceConflictException.class,()->decide(f.b,first.id(),Action.CONFIRM));
        assertEquals(SessionStatus.PROPOSED,service.detail(f.a.getId(),first.id()).status());
    }
    @Test void completionRequiresBothDirectionsAndIndependentConfirmations() {
        F f=fixture();
        var a=propose(f,false,"2030-01-07T10:00",60); decide(f.b,a.id(),Action.CONFIRM);
        var b=propose(f,true,"2030-01-07T11:00",60); decide(f.b,b.id(),Action.CONFIRM);
        assertThrows(ResourceConflictException.class,()->service.completeExchange(f.a.getId(),f.exchange.id()));
        assertThrows(ResourceConflictException.class,()->decide(f.a,a.id(),Action.COMPLETE));
        clock.set(Instant.parse("2030-01-07T12:00:00Z"));
        var one=decide(f.a,a.id(),Action.COMPLETE);
        assertEquals(SessionStatus.CONFIRMED,one.status()); assertNotNull(one.teacherCompletedAt());
        assertEquals(one.teacherCompletedAt(),decide(f.a,a.id(),Action.COMPLETE).teacherCompletedAt());
        assertEquals(SessionStatus.COMPLETED,decide(f.b,a.id(),Action.COMPLETE).status());
        assertEquals(SessionStatus.COMPLETED,decide(f.a,a.id(),Action.COMPLETE).status());
        assertThrows(ResourceConflictException.class,()->service.completeExchange(f.a.getId(),f.exchange.id()));
        decide(f.a,b.id(),Action.COMPLETE); decide(f.b,b.id(),Action.COMPLETE);
        assertEquals(2,service.statistics(f.a.getId()).completed());
        var first=service.completeExchange(f.a.getId(),f.exchange.id());
        assertEquals(ExchangeStatus.ACCEPTED,first.status()); assertNotNull(first.senderCompletionAt());
        var completed=service.completeExchange(f.b.getId(),f.exchange.id());
        assertEquals(ExchangeStatus.COMPLETED,completed.status());
        assertEquals(completed.status(),service.completeExchange(f.b.getId(),f.exchange.id()).status());
        assertEquals(2,service.exchangeSessions(f.a.getId(),f.exchange.id(),0,20).totalElements());
        assertEquals(2,jdbc.queryForObject("select count(*) from notifications where session_id=? and type='SESSION_COMPLETED'",
            Integer.class,a.id()));
        assertEquals(1,jdbc.queryForObject("select count(*) from notifications where exchange_id=? and type='EXCHANGE_COMPLETED'",
            Integer.class,f.exchange.id()));
        assertThrows(ResourceConflictException.class,()->decide(f.a,a.id(),Action.CANCEL));
    }
    @Test void exchangeCancellationCascadesAndPreservesCompletedHistory() {
        F f=fixture();
        var past=propose(f,false,"2030-01-07T10:00",30); decide(f.b,past.id(),Action.CONFIRM);
        var future=propose(f,true,"2030-01-07T11:00",30); decide(f.b,future.id(),Action.CONFIRM);
        var proposal=propose(f,false,"2030-01-08T10:00",30);
        clock.set(Instant.parse("2030-01-07T10:30:00Z"));
        decide(f.a,past.id(),Action.COMPLETE); decide(f.b,past.id(),Action.COMPLETE);
        exchangeService.change(f.a.getId(),f.exchange.id(),ExchangeStatus.CANCELLED,"Changed plans");
        assertEquals(SessionStatus.COMPLETED,service.detail(f.b.getId(),past.id()).status());
        assertEquals(SessionStatus.CANCELLED,service.detail(f.b.getId(),future.id()).status());
        assertEquals(SessionStatus.CANCELLED,service.detail(f.b.getId(),proposal.id()).status());
        assertThrows(ResourceConflictException.class,()->decide(f.b,future.id(),Action.CONFIRM));
    }
    @Test void completionConfirmationIsClearedWhenNewSessionIsProposed() {
        F f=fixture();
        var a=propose(f,false,"2030-01-07T10:00",30); decide(f.b,a.id(),Action.CONFIRM);
        var b=propose(f,true,"2030-01-07T11:00",30); decide(f.b,b.id(),Action.CONFIRM);
        clock.set(Instant.parse("2030-01-07T12:00:00Z"));
        for(var s:List.of(a,b)){decide(f.a,s.id(),Action.COMPLETE);decide(f.b,s.id(),Action.COMPLETE);}
        assertNotNull(service.completeExchange(f.a.getId(),f.exchange.id()).senderCompletionAt());
        propose(f,false,"2030-01-08T10:00",30);
        assertThrows(ResourceConflictException.class,()->service.completeExchange(f.b.getId(),f.exchange.id()));
    }
    private String race(Callable<?> call,CountDownLatch ready,CountDownLatch start) throws Exception {
        ready.countDown();start.await();
        try{call.call();return "ok";}catch(ResourceConflictException e){return "conflict";}
    }
    @Test void concurrentConfirmationsAcrossExchangesShareParticipantLock() throws Exception {
        F f=fixture();
        var e=exchangeService.create(f.a.getId(),new ExchangeRequestCreate(f.c.getId(),f.java.getId(),f.python.getId(),null));
        e=exchangeService.change(f.c.getId(),e.id(),ExchangeStatus.ACCEPTED,null);
        var s=propose(f,false,"2030-01-07T10:00",60);
        var other=service.propose(f.a.getId(),new SessionProposalRequest(e.id(),f.a.getId(),f.c.getId(),f.java.getId(),
            "Other lesson","Practice",LocalDateTime.parse("2030-01-07T10:00"),null,"UTC",60,false));
        var ready=new CountDownLatch(2);var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try {
            var one=pool.submit(()->race(()->decide(f.b,s.id(),Action.CONFIRM),ready,start));
            var two=pool.submit(()->race(()->decide(f.c,other.id(),Action.CONFIRM),ready,start));
            assertTrue(ready.await(10,TimeUnit.SECONDS));start.countDown();
            var results=List.of(one.get(30,TimeUnit.SECONDS),two.get(30,TimeUnit.SECONDS));
            assertEquals(1,Collections.frequency(results,"ok"));assertEquals(1,Collections.frequency(results,"conflict"));
        }finally{start.countDown();pool.shutdownNow();}
    }
    @Test void proposalRetriesShareOneSessionAndNotification() throws Exception {
        F f=fixture();
        var input=proposal(f,false,"2030-01-07T10:00",60,false);
        String key=UUID.randomUUID().toString();
        var ready=new CountDownLatch(2);var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try {
            Callable<SessionView> call=()->{ready.countDown();start.await();return service.propose(f.a.getId(),input,key);};
            var one=pool.submit(call);var two=pool.submit(call);
            assertTrue(ready.await(10,TimeUnit.SECONDS));start.countDown();
            var a=one.get(30,TimeUnit.SECONDS);var b=two.get(30,TimeUnit.SECONDS);
            assertEquals(a.id(),b.id());
            assertEquals(1,jdbc.queryForObject("select count(*) from notifications where session_id=? and type='SESSION_PROPOSED'",
                Integer.class,a.id()));
            var changed=new SessionProposalRequest(input.exchangeId(),input.teacherId(),input.learnerId(),input.skillId(),
                "Different title",input.objectives(),input.localStart(),input.offset(),input.timezone(),input.durationMinutes(),false);
            assertThrows(ResourceConflictException.class,()->service.propose(f.a.getId(),changed,key));
            assertThrows(InvalidRequestException.class,()->service.propose(f.a.getId(),input,"invalid"));
            decide(f.a,a.id(),Action.CANCEL);
            assertEquals(SessionStatus.CANCELLED,service.propose(f.a.getId(),input,key).status());
            var unkeyed=service.propose(f.a.getId(),input);
            assertEquals(unkeyed.id(),service.propose(f.a.getId(),input).id());
        } finally {start.countDown();pool.shutdownNow();}
    }
    @Test void transactionRollbackAndApiFilters() throws Exception {
        F f=fixture();
        tx.executeWithoutResult(t->{propose(f,false,"2030-01-07T10:00",30);t.setRollbackOnly();});
        assertEquals(0,service.statistics(f.a.getId()).pendingProposals());
        var s=propose(f,false,"2030-01-07T10:00",30);
        mvc.perform(get("/api/sessions").param("status","PROPOSED").param("exchangeId",f.exchange.id().toString())
            .param("from","2030-01-07T09:00:00Z").param("to","2030-01-07T11:00:00Z").param("size","1").with(auth(f.b)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(patch("/api/sessions/"+s.id()+"/confirm").with(auth(f.c)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/exchanges/"+f.exchange.id()+"/sessions").with(auth(f.c))).andExpect(status().isNotFound());
        mvc.perform(patch("/api/exchanges/"+f.exchange.id()+"/complete").with(auth(f.c)).with(csrf())).andExpect(status().isNotFound());
    }
}

