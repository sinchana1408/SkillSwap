package com.skillswap;

import com.fasterxml.jackson.databind.ObjectMapper;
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
class ReputationIntegrationTest {
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired CategoryRepository categories;
    @Autowired SkillRepository catalog;
    @Autowired UserSkillRepository assignments;
    @Autowired ExchangeRequestRepository exchanges;
    @Autowired LearningSessionRepository sessions;
    @Autowired ReviewRepository reviews;
    @Autowired ReviewAuditRepository audits;
    @Autowired NotificationRepository notifications;
    @Autowired SafetyReportRepository reports;
    @Autowired ReviewService reviewService;
    @Autowired SafetyService safety;
    @Autowired NotificationPreferencesService preferences;
    @Autowired ExchangeNotificationService inbox;
    @Autowired NotificationPublisher publisher;
    @Autowired AnnouncementService announcements;
    @Autowired SessionReminderWorker reminders;
    @Autowired ExchangeService exchangeService;
    @Autowired SessionService sessionService;
    @Autowired SkillMatchingService matching;
    @Autowired MutableSchedulingClock clock;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    static final Instant BASE=Instant.parse("2030-01-07T08:00:00Z");
    @BeforeEach void reset(){clock.set(BASE);}
    String suffix(){return UUID.randomUUID().toString().replace("-","").substring(0,10);}
    User user(){String s=suffix();return users.saveAndFlush(new User(s+"@example.test","u_"+s,"!disabled-test!",
        "Fictional "+s,null,"UTC",roles.findById(UserRole.USER).orElseThrow()));}
    Skill skill(String name){return catalog.saveAndFlush(new Skill(name+" "+suffix(),categories.findByActiveTrueOrderByNameAsc().get(0)));}
    void assign(User u,Skill s,SkillType type){
        var a=new UserSkill(u,s,type,2);
        a.update(Proficiency.INTERMEDIATE,type==SkillType.TEACH?"Fictional practice":null,null,
            type==SkillType.LEARN?Proficiency.ADVANCED:null,type==SkillType.LEARN?"Practice concepts":null);
        assignments.saveAndFlush(a);
    }
    record F(User teacher,User learner,User other,Skill skill,Skill reverse,ExchangeRequestResponse exchange) {}
    F fixture(){
        User a=user(),b=user(),c=user();Skill java=skill("Java"),python=skill("Python");
        assign(a,java,SkillType.TEACH);assign(a,python,SkillType.LEARN);
        assign(b,python,SkillType.TEACH);assign(b,java,SkillType.LEARN);
        var e=exchangeService.create(a.getId(),new ExchangeRequestCreate(b.getId(),java.getId(),python.getId(),null));
        e=exchangeService.change(b.getId(),e.id(),ExchangeStatus.ACCEPTED,null);
        return new F(a,b,c,java,python,e);
    }
    LearningSession session(F f,boolean completed){
        var exchange=exchanges.findById(f.exchange.id()).orElseThrow();
        var now=LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC);
        var s=new LearningSession(exchange,f.teacher,f.teacher,f.learner,f.skill,f.skill.getName(),
            "Fictional lesson","Practice concepts",now.plusHours(23),now.plusHours(24),60,"UTC",false);
        s.confirm(now);
        if(completed){s.confirmCompletion(f.teacher.getId(),now);s.confirmCompletion(f.learner.getId(),now);}
        return sessions.saveAndFlush(s);
    }
    ReviewRequest request(long id,int n,boolean learner){
        return new ReviewRequest(id,n,n,n,n,learner?n:null,learner?Set.of(FeedbackCategory.CLEAR_EXPLANATIONS):Set.of(FeedbackCategory.PREPARED_LEARNER));
    }
    RequestPostProcessor auth(User u){return jwt().jwt(j->j.subject(u.getId().toString())).authorities(new SimpleGrantedAuthority("ROLE_USER"));}
    long count(User u,String type){return jdbc.queryForObject("select count(*) from notifications where user_id=? and type=?",Long.class,u.getId(),type);}

    @Test void reviewsRequireBothParticipantsAndValidateRoles(){
        F f=fixture();var s=session(f,true);long id=s.getId();
        assertThrows(EntityNotFoundException.class,()->reviewService.submit(f.other.getId(),request(id,5,true)));
        assertThrows(InvalidRequestException.class,()->reviewService.submit(f.learner.getId(),request(id,6,true)));
        assertThrows(InvalidRequestException.class,()->reviewService.submit(f.teacher.getId(),request(id,4,true)));
        assertThrows(InvalidRequestException.class,()->reviewService.submit(f.learner.getId(),request(id,4,false)));
        assertThrows(InvalidRequestException.class,()->reviewService.submit(f.teacher.getId(),
            new ReviewRequest(id,4,4,4,4,null,Set.of(FeedbackCategory.CLEAR_EXPLANATIONS))));
        var a=reviewService.submit(f.learner.getId(),request(id,5,true));
        var b=reviewService.submit(f.teacher.getId(),request(id,3,false));
        assertEquals(f.teacher.getId(),a.recipientId());assertEquals(f.learner.getId(),b.recipientId());
        assertEquals(1,count(f.teacher,"REVIEW_RECEIVED"));assertEquals(1,count(f.learner,"REVIEW_RECEIVED"));
        assertThrows(ResourceConflictException.class,()->reviewService.submit(f.learner.getId(),request(id,5,true)));
    }
    @Test void unfinishedAndCancelledSessionsCannotBeReviewed(){
        F f=fixture();var s=session(f,false);
        assertThrows(ResourceConflictException.class,()->reviewService.submit(f.learner.getId(),request(s.getId(),4,true)));
        s.confirmCompletion(f.teacher.getId(),LocalDateTime.now(ZoneOffset.UTC));sessions.saveAndFlush(s);
        assertThrows(ResourceConflictException.class,()->reviewService.submit(f.learner.getId(),request(s.getId(),4,true)));
        var cancelled=sessions.findById(s.getId()).orElseThrow();
        cancelled.cancel(LocalDateTime.now(ZoneOffset.UTC),"Changed plans");sessions.saveAndFlush(cancelled);
        assertThrows(ResourceConflictException.class,()->reviewService.submit(f.learner.getId(),request(s.getId(),4,true)));
        assertEquals(0,reviewService.eligibleSessions(f.learner.getId(),0,10).totalElements());
    }
    @Test void concurrentDuplicateIsSerialized() throws Exception {
        F f=fixture();var s=session(f,true);var gate=new CountDownLatch(1);
        var pool=Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> work=()->{gate.await();try{reviewService.submit(f.learner.getId(),request(s.getId(),5,true));return true;}
                catch(ResourceConflictException expected){return false;}};
            var a=pool.submit(work);var b=pool.submit(work);gate.countDown();
            assertNotEquals(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS));
            assertEquals(1,count(f.teacher,"REVIEW_RECEIVED"));
        } finally {pool.shutdownNow();}
    }
    @Test void editWithdrawAndHiddenReviewsChangeAggregatesAndMatching(){
        F f=fixture();var s=session(f,true);
        double before=matching.detail(f.learner.getId(),f.teacher.getId()).breakdown().quality();
        var r=reviewService.submit(f.learner.getId(),request(s.getId(),5,true));
        var summary=reviewService.summary(f.learner.getId(),f.teacher.getId());
        assertEquals(5.0,summary.averageOverall());assertEquals(1,summary.five());assertEquals(1,summary.completedSessions());
        assertTrue(matching.detail(f.learner.getId(),f.teacher.getId()).breakdown().quality()>before);
        assertThrows(EntityNotFoundException.class,()->reviewService.edit(f.other.getId(),r.id(),request(s.getId(),2,true)));
        reviewService.edit(f.learner.getId(),r.id(),request(s.getId(),2,true));
        summary=reviewService.summary(f.learner.getId(),f.teacher.getId());
        assertEquals(2.0,summary.averageOverall());assertEquals(1,summary.two());assertEquals(2.0,summary.averageTeaching());
        clock.set(BASE.plus(Duration.ofHours(49)));
        assertThrows(ResourceConflictException.class,()->reviewService.edit(f.learner.getId(),r.id(),request(s.getId(),4,true)));
        assertThrows(EntityNotFoundException.class,()->reviewService.withdraw(f.other.getId(),r.id()));
        reviewService.withdraw(f.learner.getId(),r.id());
        summary=reviewService.summary(f.learner.getId(),f.teacher.getId());
        assertNull(summary.averageOverall());assertEquals(0,summary.total());assertNull(summary.averageTeaching());
        assertEquals(0,reviewService.published(f.learner.getId(),f.teacher.getId(),null,null,0,10,"createdAt",
            org.springframework.data.domain.Sort.Direction.DESC).totalElements());
        assertEquals(3,jdbc.queryForObject("select count(*) from review_audit where review_id=?",Integer.class,r.id()));
        assertThrows(ResourceConflictException.class,()->reviewService.submit(f.learner.getId(),request(s.getId(),5,true)));
        var legacy=reviews.saveAndFlush(new Review(exchanges.findById(f.exchange.id()).orElseThrow(),f.learner,f.teacher,4,"Legacy"));
        assertEquals(ReviewStatus.HIDDEN,legacy.getStatus());assertEquals(0,reviewService.summary(f.other.getId(),f.teacher.getId()).total());
    }
    @Test void publicEndpointsValidatePrivacyFiltersAndAuthentication() throws Exception {
        F f=fixture();var s=session(f,true);
        mvc.perform(post("/api/reviews").with(auth(f.learner)).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(request(s.getId(),0,true)))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/reviews").with(auth(f.other)).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(request(s.getId(),4,true)))).andExpect(status().isNotFound());
        reviewService.submit(f.learner.getId(),request(s.getId(),4,true));
        mvc.perform(get("/api/users/"+f.teacher.getId()+"/reviews").param("rating","4").param("skillId",f.skill.getId().toString())
            .param("size","1").with(auth(f.other))).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].authorId").doesNotExist())
            .andExpect(jsonPath("$.content[0].sessionId").doesNotExist()).andExpect(jsonPath("$.content[0].email").doesNotExist());
        mvc.perform(get("/api/users/"+f.teacher.getId()+"/rating-summary").with(auth(f.other))).andExpect(status().isOk())
            .andExpect(jsonPath("$.four").value(1));
        mvc.perform(get("/api/reviews/me/submitted").param("rating","4").param("skillId",f.skill.getId().toString())
            .with(auth(f.learner))).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/reviews/me/received").param("rating","3").with(auth(f.teacher)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/reviews/me/received")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/reports").with(auth(f.other)).contentType("application/json").content("{}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/reports").with(csrf()).contentType("application/json").content("{}"))
            .andExpect(status().isUnauthorized());
    }
    @Test void publicProfilesSuppressContactTextAndPrivateSkillNotes() throws Exception {
        User owner=user(),viewer=user();Skill s=skill("Privacy");
        owner.updateProfile("contact@example.test","Reach me at https://example.test","UTC");users.saveAndFlush(owner);
        var assignment=new UserSkill(owner,s,SkillType.LEARN,2);
        assignment.update(Proficiency.INTERMEDIATE,null,null,Proficiency.ADVANCED,"contact@example.test");
        assignments.saveAndFlush(assignment);
        mvc.perform(get("/api/users/"+owner.getId()).with(auth(viewer))).andExpect(status().isOk())
            .andExpect(jsonPath("$.displayName").value(owner.getUsername())).andExpect(jsonPath("$.bio").doesNotExist())
            .andExpect(jsonPath("$.learningSkills[0].learningObjective").doesNotExist());
        mvc.perform(put("/api/users/me").with(auth(owner)).with(csrf()).contentType("application/json")
            .content("{\"displayName\":\"Example\",\"bio\":\"contact@example.test\",\"timezone\":\"UTC\"}"))
            .andExpect(status().isBadRequest());
    }
    @Test void moderatorHidingRemovesPublishedRatingAndPreservesAudit(){
        F f=fixture();var s=session(f,true);var r=reviewService.submit(f.learner.getId(),request(s.getId(),5,true));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,()->reviewService.hide(f.other.getId(),r.id()));
        String key=suffix();var admin=users.saveAndFlush(new User(key+"@example.test","admin_"+key,"!disabled-test!",
            "Fictional moderator",null,"UTC",roles.findById(UserRole.ADMIN).orElseThrow()));
        reviewService.hide(admin.getId(),r.id());reviewService.hide(admin.getId(),r.id());
        assertNull(reviewService.summary(f.other.getId(),f.teacher.getId()).averageOverall());
        assertEquals(2,jdbc.queryForObject("select count(*) from review_audit where review_id=?",Integer.class,r.id()));
    }
    @Test void inboxOwnershipPreferencesAndDismissal() throws Exception {
        F f=fixture();var s=session(f,true);
        var r=reviewService.submit(f.learner.getId(),request(s.getId(),4,true));
        assertTrue(inbox.unread(f.teacher.getId())>=1);
        var n=inbox.mine(f.teacher.getId(),0,20,"REVIEW_RECEIVED",false).content().get(0);
        assertThrows(EntityNotFoundException.class,()->inbox.read(f.other.getId(),n.id()));
        assertThrows(EntityNotFoundException.class,()->inbox.dismiss(f.other.getId(),n.id()));
        long unread=inbox.unread(f.teacher.getId());inbox.read(f.teacher.getId(),n.id());
        assertEquals(unread-1,inbox.unread(f.teacher.getId()));
        inbox.readAll(f.teacher.getId());assertEquals(0,inbox.unread(f.teacher.getId()));
        inbox.dismiss(f.teacher.getId(),n.id());
        assertEquals(0,inbox.mine(f.teacher.getId(),0,10,"REVIEW_RECEIVED",null).totalElements());
        preferences.update(f.teacher.getId(),new NotificationPreferencesRequest(false,false,false,false,true));
        assertFalse(preferences.values(f.teacher.getId()).reviews());
        var second=session(f,true);reviewService.submit(f.learner.getId(),request(second.getId(),5,true));
        assertEquals(1,count(f.teacher,"REVIEW_RECEIVED"));
        assertTrue(preferences.enabled(f.teacher.getId(),"SECURITY_NOTICE"));
    }
    @Test void reminderIsIdempotentAndRecalculatedAfterReschedule(){
        F f=fixture();var s=session(f,false);
        reminders.process(s.getId());reminders.process(s.getId());
        assertEquals(1,count(f.teacher,"SESSION_REMINDER_24H"));
        clock.set(BASE.plus(Duration.ofHours(22)).plusSeconds(30*60));
        reminders.process(s.getId());reminders.process(s.getId());
        assertEquals(1,count(f.teacher,"SESSION_REMINDER_1H"));
    }
    @Test void cancellationAndPreferencesSuppressReminders(){
        F f=fixture();var s=session(f,false);
        preferences.update(f.teacher.getId(),new NotificationPreferencesRequest(true,true,false,true,false));
        reminders.process(s.getId());assertEquals(0,count(f.teacher,"SESSION_REMINDER_24H"));
        assertEquals(1,count(f.learner,"SESSION_REMINDER_24H"));
        s.cancel(LocalDateTime.ofInstant(BASE,ZoneOffset.UTC),"Changed plans");sessions.saveAndFlush(s);
        clock.set(BASE.plus(Duration.ofHours(23)).plusSeconds(30*60));
        reminders.process(s.getId());assertEquals(0,count(f.learner,"SESSION_REMINDER_1H"));
    }
    @Test void rescheduledRemindersUseNewStartAndDoNotDuplicate(){
        F f=fixture();var s=session(f,false);reminders.process(s.getId());
        s.proposeReschedule();s=sessions.saveAndFlush(s);
        assertTrue(reminders.candidates().contains(s.getId()));reminders.process(s.getId());
        assertEquals(1,count(f.teacher,"SESSION_REMINDER_24H"));
        var start=LocalDateTime.ofInstant(BASE,ZoneOffset.UTC).plusHours(5);
        s.replaceSchedule(start,start.plusHours(1),60,"UTC",LocalDateTime.ofInstant(BASE,ZoneOffset.UTC));sessions.saveAndFlush(s);
        reminders.process(s.getId());reminders.process(s.getId());
        assertEquals(2,count(f.teacher,"SESSION_REMINDER_24H"));
        clock.set(BASE.plus(Duration.ofHours(4)).plusSeconds(15*60));reminders.process(s.getId());reminders.process(s.getId());
        assertEquals(1,count(f.teacher,"SESSION_REMINDER_1H"));
    }
    @Test void blockPreventsDiscoveryMatchingExchangeAndScheduling() throws Exception {
        F f=fixture();
        var start=LocalDateTime.ofInstant(BASE,ZoneOffset.UTC).plusHours(3);
        var proposal=new SessionProposalRequest(f.exchange.id(),f.teacher.getId(),f.learner.getId(),f.skill.getId(),
            "Fictional lesson","Practice concepts",start,null,"UTC",60,true);
        safety.block(f.teacher.getId(),f.learner.getId());safety.block(f.teacher.getId(),f.learner.getId());
        assertEquals(1,safety.blocked(f.teacher.getId()).size());
        assertThrows(InvalidRequestException.class,()->safety.block(f.teacher.getId(),f.teacher.getId()));
        assertThrows(EntityNotFoundException.class,()->matching.detail(f.teacher.getId(),f.learner.getId()));
        assertThrows(EntityNotFoundException.class,()->matching.detail(f.learner.getId(),f.teacher.getId()));
        assertThrows(EntityNotFoundException.class,()->exchangeService.create(f.teacher.getId(),
            new ExchangeRequestCreate(f.learner.getId(),f.skill.getId(),f.reverse.getId(),null)));
        assertThrows(EntityNotFoundException.class,()->sessionService.propose(f.teacher.getId(),proposal));
        mvc.perform(get("/api/users/"+f.learner.getId()).with(auth(f.teacher))).andExpect(status().isNotFound());
        mvc.perform(get("/api/users/search").param("q",f.learner.getUsername()).with(auth(f.teacher)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        safety.unblock(f.teacher.getId(),f.learner.getId());
        assertNotNull(matching.detail(f.teacher.getId(),f.learner.getId()));
    }
    @Test void reportsAreConfidentialAndRestrictedToAuthorizedTargets() throws Exception {
        F f=fixture();var s=session(f,true);var r=reviewService.submit(f.learner.getId(),request(s.getId(),4,true));
        var target=com.skillswap.entity.SafetyReport.Target.REVIEW;
        var reason=com.skillswap.entity.SafetyReport.Reason.SPAM;
        safety.report(f.other.getId(),new SafetyReportRequest(target,r.id(),reason));
        safety.report(f.other.getId(),new SafetyReportRequest(target,r.id(),reason));
        assertEquals(1,jdbc.queryForObject("select count(*) from safety_reports where reporter_id=? and target_id=?",
            Integer.class,f.other.getId(),r.id()));
        assertThrows(EntityNotFoundException.class,()->safety.report(f.other.getId(),
            new SafetyReportRequest(com.skillswap.entity.SafetyReport.Target.EXCHANGE,f.exchange.id(),reason)));
        assertThrows(InvalidRequestException.class,()->safety.report(f.other.getId(),
            new SafetyReportRequest(com.skillswap.entity.SafetyReport.Target.USER,f.other.getId(),reason)));
        mvc.perform(get("/api/reports").with(auth(f.teacher))).andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/api/reports").with(auth(f.other)).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(new SafetyReportRequest(com.skillswap.entity.SafetyReport.Target.USER,f.teacher.getId(),reason))))
            .andExpect(status().isAccepted()).andExpect(content().string(""));
    }
    @Test void notificationRollsBackWithOwningTransaction(){
        F f=fixture();var s=session(f,false);
        assertThrows(IllegalStateException.class,()->tx.execute(status->{
            publisher.session(f.teacher,s,"ROLLBACK_TEST","SESSION_TEST","Safe message");
            throw new IllegalStateException("rollback");
        }));
        assertEquals(0,count(f.teacher,"SESSION_TEST"));
    }
    @Test void announcementsRequireAdminRespectPreferencesAndDeduplicate() throws Exception {
        User receiver=user(),disabled=user();String s=suffix();
        var admin=users.saveAndFlush(new User(s+"@example.test","admin_"+s,"!disabled-test!","Fictional admin",null,"UTC",
            roles.findById(UserRole.ADMIN).orElseThrow()));
        preferences.update(receiver.getId(),new NotificationPreferencesRequest(true,true,true,true,true));
        var req=new AnnouncementRequest(UUID.randomUUID(),SystemAnnouncement.Kind.FEATURE_UPDATE);
        assertThrows(org.springframework.security.access.AccessDeniedException.class,()->announcements.publish(disabled.getId(),req));
        long id=announcements.publish(admin.getId(),req);
        assertEquals(id,announcements.publish(admin.getId(),req));
        assertEquals(1,count(receiver,"SYSTEM_ANNOUNCEMENT"));assertEquals(0,count(disabled,"SYSTEM_ANNOUNCEMENT"));
        assertThrows(ResourceConflictException.class,()->announcements.publish(admin.getId(),
            new AnnouncementRequest(req.requestKey(),SystemAnnouncement.Kind.MAINTENANCE_NOTICE)));
        mvc.perform(post("/api/admin/announcements").with(auth(disabled)).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(req))).andExpect(status().isForbidden());
    }
}

