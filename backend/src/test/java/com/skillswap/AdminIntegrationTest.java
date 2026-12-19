package com.skillswap;

import com.fasterxml.jackson.databind.*;
import com.skillswap.dto.*;
import com.skillswap.dto.AdminDtos.*;
import com.skillswap.entity.*;
import com.skillswap.exception.*;
import com.skillswap.repository.*;
import com.skillswap.service.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.*;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="app.security.exchange-requests-per-minute=10000")
@AutoConfigureMockMvc @ActiveProfiles("test")
class AdminIntegrationTest {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate db;
    @Autowired UserRepository users; @Autowired RoleRepository roles; @Autowired RefreshTokenRepository tokens;
    @Autowired CategoryRepository categories; @Autowired SkillRepository skills; @Autowired UserSkillRepository assignments;
    @Autowired ExchangeRequestRepository exchanges; @Autowired LearningSessionRepository sessions;
    @Autowired ReviewService reviews; @Autowired SafetyService safety; @Autowired ExchangeService exchangeService;
    @Autowired SkillMatchingService matching; @Autowired SessionService sessionService;
    @Autowired NotificationPreferencesService preferences; @Autowired AdminCommandService commands;
    @Autowired AdminAnnouncementService announcements; @Autowired PasswordEncoder passwords; @Autowired TransactionTemplate tx;
    private static String suffix(){return UUID.randomUUID().toString().replace("-","").substring(0,12);}
    record Person(User user,String password){}
    Person person(UserRole role){
        String id=suffix(), password=UUID.randomUUID()+"A!1";
        return new Person(users.saveAndFlush(new User(id+"@example.test","p_"+id,passwords.encode(password),
            "Fictional "+id,null,"UTC",roles.findById(role).orElseThrow())),password);
    }
    RequestPostProcessor auth(Person p){
        return jwt().jwt(j->j.subject(p.user().getId().toString()))
            .authorities(new SimpleGrantedAuthority("ROLE_"+p.user().getRole().getName()));
    }
    RequestPostProcessor adminCsrf(){
        return request->{String value=UUID.randomUUID().toString();request.setCookies(new Cookie("XSRF-TOKEN",value));
            request.addHeader("X-XSRF-TOKEN",value);return request;};
    }
    ResultActions getAs(Person p,String path)throws Exception{return mvc.perform(get("/api/admin"+path).with(auth(p)));}
    ResultActions send(Person p,RequestBuilder request)throws Exception{return mvc.perform(request);}
    ResultActions patchAs(Person p,String path,Object data)throws Exception{
        var r=patch("/api/admin"+path).with(auth(p)).with(adminCsrf());
        if(data!=null)r.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(data));
        return mvc.perform(r);
    }
    ResultActions postAs(Person p,String path,Object data)throws Exception{
        return mvc.perform(post("/api/admin"+path).with(auth(p)).with(adminCsrf())
            .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(data)));
    }
    JsonNode body(ResultActions result)throws Exception{
        return json.readTree(result.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }
    MvcResult login(Person p)throws Exception{
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(Map.of("email",p.user().getEmail(),"password",p.password()))))
            .andExpect(status().isOk()).andReturn();
    }
    String access(MvcResult result)throws Exception{return json.readTree(result.getResponse().getContentAsByteArray()).get("accessToken").asText();}
    Cookie refresh(MvcResult result){
        String c=result.getResponse().getHeader("Set-Cookie").split(";",2)[0];
        return new Cookie("skillswap_refresh",c.substring(c.indexOf('=')+1));
    }
    long count(String sql,Object... args){return db.queryForObject(sql,Long.class,args);}
    void assign(User u,Skill s,SkillType type){
        var a=new UserSkill(u,s,type,2);
        a.update(Proficiency.INTERMEDIATE,type==SkillType.TEACH?"Fictional practice":null,null,
            type==SkillType.LEARN?Proficiency.ADVANCED:null,type==SkillType.LEARN?"Practice fundamentals":null);
        assignments.saveAndFlush(a);
    }
    record Fixture(Person admin,Person a,Person b,Skill skill,Skill reverse,ExchangeRequestResponse exchange){}
    Fixture fixture(){
        var admin=person(UserRole.ADMIN);var a=person(UserRole.USER);var b=person(UserRole.USER);
        Category c=categories.findByActiveTrueOrderByNameAsc().get(0);
        Skill x=skills.saveAndFlush(new Skill("Fictional A "+suffix(),c)),y=skills.saveAndFlush(new Skill("Fictional B "+suffix(),c));
        assign(a.user(),x,SkillType.TEACH);assign(a.user(),y,SkillType.LEARN);
        assign(b.user(),y,SkillType.TEACH);assign(b.user(),x,SkillType.LEARN);
        var e=exchangeService.create(a.user().getId(),new ExchangeRequestCreate(b.user().getId(),x.getId(),y.getId(),null));
        return new Fixture(admin,a,b,x,y,e);
    }
    @Test void authorizationAndRegistrationCannotEscalate()throws Exception{
        var admin=person(UserRole.ADMIN);var user=person(UserRole.USER);
        mvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());
        getAs(user,"/dashboard").andExpect(status().isForbidden());
        getAs(admin,"/dashboard").andExpect(status().isOk());
        mvc.perform(patch("/api/admin/users/"+user.user().getId()+"/suspend").with(auth(admin)))
            .andExpect(status().isForbidden());
        String p=UUID.randomUUID()+"A!1",n=suffix();
        var registration=new HashMap<String,Object>(Map.of("fullName","Fictional User","username","u_"+n,
            "email",n+"@example.test","password",p,"confirmPassword",p,"role","ADMIN"));
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(registration))).andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/audit-logs").with(auth(admin)).with(csrf()))
            .andExpect(result->assertTrue(result.getResponse().getStatus()>=400));
    }
    @Test void suspensionRevokesAccessAndRefreshAndKeepsHistory()throws Exception{
        var f=fixture();var session=login(f.b());String old=access(session);Cookie refresh=refresh(session);
        long id=f.b().user().getId();
        mvc.perform(get("/api/users/search").param("q",f.b().user().getUsername()).with(auth(f.a())))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        patchAs(f.admin(),"/users/"+id+"/suspend",Map.of("reason","Fictional policy concern")).andExpect(status().isOk());
        mvc.perform(get("/api/users/search").param("q",f.b().user().getUsername()).with(auth(f.a())))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/users/"+id).with(auth(f.a()))).andExpect(status().isNotFound());
        assertThrows(jakarta.persistence.EntityNotFoundException.class,()->matching.detail(f.a().user().getId(),id));
        mvc.perform(get("/api/users/me").header("Authorization","Bearer "+old)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").with(csrf()).cookie(refresh)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(Map.of("email",f.b().user().getEmail(),"password",f.b().password()))))
            .andExpect(status().isUnauthorized());
        assertEquals(0,count("select count(*) from refresh_tokens where user_id=? and revoked_at is null",id));
        assertEquals(1,count("select count(*) from exchange_requests where id=?",f.exchange().id()));
        assertThrows(InvalidRequestException.class,()->exchangeService.create(f.a().user().getId(),
            new ExchangeRequestCreate(id,f.skill().getId(),f.reverse().getId(),null)));
        patchAs(f.admin(),"/users/"+id+"/reactivate",null).andExpect(status().isOk());
        mvc.perform(get("/api/users/me").header("Authorization","Bearer "+old)).andExpect(status().isUnauthorized());
        assertNotNull(access(login(f.b())));
        assertEquals(2,count("select count(*) from admin_audit_logs where target_type='USER' and target_id=? and action_type in ('ACCOUNT_SUSPENDED','ACCOUNT_REACTIVATED')",id));
        patchAs(f.admin(),"/users/"+f.admin().user().getId()+"/suspend",Map.of("reason","Fictional reason"))
            .andExpect(status().isConflict());
    }
    @Test void catalogValidationFilteringAndHistoricalReferences()throws Exception{
        var f=fixture();String name="Fictional category "+suffix();
        JsonNode category=body(postAs(f.admin(),"/categories",Map.of("name",name,"description","Fictional category")));
        long c=category.get("id").asLong();
        postAs(f.admin(),"/categories",Map.of("name","  "+name.toUpperCase(Locale.ROOT)+"  ","description","Duplicate"))
            .andExpect(status().isConflict());
        JsonNode skill=body(postAs(f.admin(),"/skills",Map.of("name","Fictional skill "+suffix(),"description","Practice","categoryId",c)));
        long s=skill.get("id").asLong();Skill saved=skills.findById(s).orElseThrow();assign(f.a().user(),saved,SkillType.TEACH);
        postAs(f.admin(),"/skills",Map.of("name",skill.get("name").asText().toUpperCase(Locale.ROOT),"description","Duplicate","categoryId",c))
            .andExpect(status().isConflict());
        body(getAs(f.admin(),"/skills?category="+c+"&sort=name&direction=ASC")).get("content");
        patchAs(f.admin(),"/skills/"+s+"/status",Map.of("active",false)).andExpect(status().isOk());
        assertTrue(skills.findActive(s).isEmpty());
        assertEquals(1,count("select count(*) from user_skills where user_id=? and skill_id=?",f.a().user().getId(),s));
        patchAs(f.admin(),"/categories/"+c+"/status",Map.of("active",false)).andExpect(status().isOk());
        patchAs(f.admin(),"/skills/"+s+"/status",Map.of("active",true)).andExpect(status().isConflict());
        assertEquals(1,count("select count(*) from skills where id=? and category_id=?",s,c));
        getAs(f.admin(),"/skills?sort=name%20desc%3Bdrop").andExpect(status().isBadRequest());
    }
    @Test void reportsAreConfidentialAndRequireExplicitStateTransitions()throws Exception{
        var admin=person(UserRole.ADMIN);var reporter=person(UserRole.USER);var target=person(UserRole.USER);
        safety.report(reporter.user().getId(),new SafetyReportRequest(SafetyReport.Target.USER,target.user().getId(),SafetyReport.Reason.USER_CONDUCT));
        long id=db.queryForObject("select id from safety_reports where reporter_id=?",Long.class,reporter.user().getId());
        JsonNode detail=body(getAs(admin,"/reports/"+id));
        assertFalse(detail.has("reporter"));assertFalse(detail.has("reporterId"));assertFalse(detail.has("email"));
        getAs(reporter,"/reports/"+id).andExpect(status().isForbidden());
        patchAs(admin,"/reports/"+id+"/start-review",null).andExpect(status().isConflict());
        patchAs(admin,"/reports/"+id+"/assign",Map.of("adminId",admin.user().getId())).andExpect(status().isOk());
        patchAs(admin,"/reports/"+id+"/start-review",null).andExpect(status().isOk());
        patchAs(admin,"/reports/"+id+"/notes",Map.of("notes","Fictional investigation note")).andExpect(status().isOk());
        patchAs(admin,"/reports/"+id+"/resolve",Map.of("action","WARN_ACCOUNT","reason","Fictional decision")).andExpect(status().isOk());
        patchAs(admin,"/reports/"+id+"/dismiss",Map.of("action","NO_ACTION","reason","Already closed")).andExpect(status().isConflict());
        assertTrue(users.findById(target.user().getId()).orElseThrow().isActive());
        assertEquals(1,count("select count(*) from admin_audit_logs where target_type='REPORT' and target_id=? and action_type='REPORT_ACCESSED'",id));
    }
    @Test void concurrentResolutionHasOneWinnerAndDismissalIsSupported()throws Exception{
        var admin=person(UserRole.ADMIN);var reporter=person(UserRole.USER);var target=person(UserRole.USER);
        safety.report(reporter.user().getId(),new SafetyReportRequest(SafetyReport.Target.USER,target.user().getId(),SafetyReport.Reason.SPAM));
        long id=db.queryForObject("select id from safety_reports where reporter_id=?",Long.class,reporter.user().getId());
        patchAs(admin,"/reports/"+id+"/assign",Map.of("adminId",admin.user().getId())).andExpect(status().isOk());
        patchAs(admin,"/reports/"+id+"/start-review",null).andExpect(status().isOk());
        var gate=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        Callable<Integer> resolve=()->{gate.await();return patchAs(admin,"/reports/"+id+"/dismiss",
            Map.of("action","NO_ACTION","reason","Fictional dismissal")).andReturn().getResponse().getStatus();};
        try{var a=pool.submit(resolve);var b=pool.submit(resolve);gate.countDown();
            assertEquals(Set.of(200,409),Set.of(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS)));
        }finally{pool.shutdownNow();}
    }
    @Test void reviewModerationChangesRatingsAndPreservesOriginal()throws Exception{
        var f=fixture();exchangeService.change(f.b().user().getId(),f.exchange().id(),ExchangeStatus.ACCEPTED,null);
        var ex=exchanges.findById(f.exchange().id()).orElseThrow();var now=LocalDateTime.now(ZoneOffset.UTC);
        var s=new LearningSession(ex,f.a().user(),f.a().user(),f.b().user(),f.skill(),f.skill().getName(),
            "Fictional lesson","Practice",now.minusHours(2),now.minusHours(1),60,"UTC",false);
        s.confirm(now.minusHours(3));s.confirmCompletion(f.a().user().getId(),now);s.confirmCompletion(f.b().user().getId(),now);
        sessions.saveAndFlush(s);
        double baseline=matching.detail(f.b().user().getId(),f.a().user().getId()).breakdown().quality();
        var r=reviews.submit(f.b().user().getId(),new ReviewRequest(s.getId(),5,5,5,5,5,Set.of(FeedbackCategory.CLEAR_EXPLANATIONS)));
        getAs(f.admin(),"/reviews/"+r.id()).andExpect(status().isOk());
        getAs(f.b(),"/reviews/"+r.id()).andExpect(status().isForbidden());
        assertEquals(1,count("select count(*) from admin_audit_logs where target_type='REVIEW' and target_id=? and action_type='REVIEW_ACCESSED'",r.id()));
        assertEquals(5.0,reviews.summary(f.b().user().getId(),f.a().user().getId()).averageOverall());
        assertTrue(matching.detail(f.b().user().getId(),f.a().user().getId()).breakdown().quality()>baseline);
        patchAs(f.admin(),"/reviews/"+r.id()+"/hide",Map.of("reason","Fictional moderation")).andExpect(status().isOk());
        assertNull(reviews.summary(f.b().user().getId(),f.a().user().getId()).averageOverall());
        assertEquals(baseline,matching.detail(f.b().user().getId(),f.a().user().getId()).breakdown().quality(),0.0001);
        patchAs(f.admin(),"/reviews/"+r.id()+"/restore",Map.of("reason","Fictional restoration")).andExpect(status().isOk());
        assertEquals(5.0,reviews.summary(f.b().user().getId(),f.a().user().getId()).averageOverall());
        assertEquals(5,db.queryForObject("select rating from reviews where id=?",Integer.class,r.id()));
    }
    @Test void suspendedParticipantCannotReceiveNewSessionProposals()throws Exception{
        var f=fixture();exchangeService.change(f.b().user().getId(),f.exchange().id(),ExchangeStatus.ACCEPTED,null);
        patchAs(f.admin(),"/users/"+f.b().user().getId()+"/suspend",Map.of("reason","Fictional reason")).andExpect(status().isOk());
        var request=new SessionProposalRequest(f.exchange().id(),f.a().user().getId(),f.b().user().getId(),
            f.skill().getId(),"Fictional lesson","Practice fundamentals",LocalDateTime.now(ZoneOffset.UTC).plusHours(2),
            "Z","UTC",60,true);
        assertThrows(ResourceConflictException.class,()->sessionService.propose(f.a().user().getId(),request));
        assertEquals(0,count("select count(*) from learning_sessions where exchange_id=?",f.exchange().id()));
    }
    @Test void administrativeCancellationPreservesHistoryAndRejectsRepeatedActions()throws Exception{
        var pending=fixture();
        long exchange=pending.exchange().id();
        patchAs(pending.admin(),"/exchanges/"+exchange+"/cancel",Map.of("reason","Fictional moderation"))
            .andExpect(status().isOk());
        assertEquals("CANCELLED",db.queryForObject("select status from exchange_requests where id=?",String.class,exchange));
        patchAs(pending.admin(),"/exchanges/"+exchange+"/cancel",Map.of("reason","Repeated action"))
            .andExpect(status().isConflict());

        var f=fixture();
        exchangeService.change(f.b().user().getId(),f.exchange().id(),ExchangeStatus.ACCEPTED,null);
        var request=new SessionProposalRequest(f.exchange().id(),f.a().user().getId(),f.b().user().getId(),
            f.skill().getId(),"Fictional lesson","Practice fundamentals",LocalDateTime.now(ZoneOffset.UTC).plusHours(2),
            "Z","UTC",60,true);
        var session=sessionService.propose(f.a().user().getId(),request);
        patchAs(f.admin(),"/sessions/"+session.id()+"/cancel",Map.of("reason","Fictional moderation"))
            .andExpect(status().isOk());
        assertEquals("CANCELLED",db.queryForObject("select status from learning_sessions where id=?",String.class,session.id()));
        patchAs(f.admin(),"/sessions/"+session.id()+"/cancel",Map.of("reason","Repeated action"))
            .andExpect(status().isConflict());
        assertEquals(1,count("select count(*) from admin_audit_logs where target_type='SESSION' and target_id=? and action_type='SESSION_CANCELLED'",session.id()));
    }
    @Test void announcementsAreDraftedPublishedAndDeduplicated()throws Exception{
        var admin=person(UserRole.ADMIN);var recipient=person(UserRole.USER);
        preferences.update(recipient.user().getId(),new NotificationPreferencesRequest(true,true,true,true,true));
        var input=Map.of("title","Fictional update","message","A local platform update.","audience","USERS");
        JsonNode draft=body(postAs(admin,"/announcements",input));long id=draft.get("id").asLong();
        assertEquals("DRAFT",draft.get("status").asText());
        assertEquals(0,count("select count(*) from notifications where user_id=? and resource_type='SYSTEM' and resource_id=?",recipient.user().getId(),id));
        patchAs(admin,"/announcements/"+id+"/publish",null).andExpect(status().isOk());
        patchAs(admin,"/announcements/"+id+"/publish",null).andExpect(status().isOk());
        assertEquals(1,count("select count(*) from notifications where user_id=? and resource_type='SYSTEM' and resource_id=?",recipient.user().getId(),id));
        patchAs(admin,"/announcements/"+id+"/archive",null).andExpect(status().isOk());
        postAs(admin,"/announcements",Map.of("title","Unsafe","message","https://example.test","audience","ALL"))
            .andExpect(status().isBadRequest());
        postAs(recipient,"/announcements",input).andExpect(status().isForbidden());
    }
    @Test void analyticsUseRealCountsAndDateWindows()throws Exception{
        var admin=person(UserRole.ADMIN);
        JsonNode dashboard=body(getAs(admin,"/dashboard?from=1900-01-01&until=1900-01-02"));
        assertEquals(count("select count(*) from users"),dashboard.get("counts").get("registeredUsers").asLong());
        assertEquals(0,dashboard.get("counts").get("newRegistrations").asLong());
        JsonNode chart=body(getAs(admin,"/analytics/registrations?from=1900-01-01&until=1900-01-02"));
        assertEquals(0,chart.get("series").get("registrations").size());
        getAs(admin,"/dashboard?from=1900-01-02&until=1900-01-01").andExpect(status().isBadRequest());
        JsonNode page=body(getAs(admin,"/users?size=1&page=0&sort=username&direction=ASC"));
        assertEquals(1,page.get("content").size());assertFalse(page.get("content").get(0).has("email"));
        assertFalse(page.get("content").get(0).has("passwordHash"));
    }
    @Test void administrativeListsApplyValidatedFiltersAndKeepPrivateFieldsOut()throws Exception{
        var f=fixture();
        long skill=f.skill().getId(),category=f.skill().getCategory().getId(),user=f.a().user().getId();
        JsonNode found=body(getAs(f.admin(),"/users?q="+f.a().user().getUsername()+"&role=USER&status=ACTIVE"));
        assertEquals(1,found.get("totalElements").asLong());
        assertEquals(user,found.get("content").get(0).get("id").asLong());
        assertFalse(found.get("content").get(0).has("email"));
        assertEquals(user,body(getAs(f.admin(),"/users/"+user)).get("id").asLong());
        assertTrue(body(getAs(f.admin(),"/categories?status=ACTIVE&sort=name&direction=ASC")).get("totalElements").asLong()>0);
        assertTrue(body(getAs(f.admin(),"/skills?category="+category+"&status=ACTIVE")).get("totalElements").asLong()>0);
        assertEquals(1,body(getAs(f.admin(),"/exchanges?skill="+skill+"&status=PENDING")).get("totalElements").asLong());
        for(String path:List.of("/sessions?skill="+skill+"&status=PROPOSED", "/reviews?skill="+skill+"&status=REPORTED",
                "/reports?type=USER&reason=SPAM&status=OPEN", "/announcements?status=DRAFT",
                "/audit-logs?targetType=USER&targetId="+user))
            assertTrue(body(getAs(f.admin(),path)).get("content").isArray(),path);
        for(String path:List.of("/users?role=ROOT", "/categories?role=ADMIN", "/skills?category=1&status=INVALID",
                "/sessions?q=practice", "/reports?type=SECRET", "/audit-logs?targetType=SECRET",
                "/users?skill="+skill, "/users?page=-1", "/users?from=2025-01-02&until=2025-01-01"))
            getAs(f.admin(),path).andExpect(status().isBadRequest());
        getAs(f.admin(),"/users?q=%25%27%20or%201%3D1%20--").andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(0));
    }
    @Test void administrativeAnalyticsCoverEverySeriesAndRejectInvalidWindows()throws Exception{
        var admin=person(UserRole.ADMIN);
        for(String type:List.of("registrations","exchanges","sessions","skills","reviews")){
            JsonNode result=body(getAs(admin,"/analytics/"+type+"?preset=7"));
            assertTrue(result.get("series").size()>0,type);
        }
        getAs(admin,"/analytics/unknown").andExpect(status().isNotFound());
        getAs(admin,"/dashboard?preset=365").andExpect(status().isBadRequest());
        getAs(admin,"/dashboard?from=2025-01-01").andExpect(status().isBadRequest());
        getAs(admin,"/dashboard?from=2020-01-01&until=2025-01-01").andExpect(status().isBadRequest());
    }
    @Test void scheduledAnnouncementsPublishOnceAndExpire()throws Exception{
        var admin=person(UserRole.ADMIN);var recipient=person(UserRole.USER);
        preferences.update(recipient.user().getId(),new NotificationPreferencesRequest(true,true,true,true,true));
        var scheduled=LocalDateTime.now(ZoneOffset.UTC).plusHours(2);
        var input=new Announcement("Fictional schedule","Local update.",Audience.USERS,scheduled,scheduled.plusHours(1));
        JsonNode draft=body(postAs(admin,"/announcements",input));long id=draft.get("id").asLong();
        assertEquals("SCHEDULED",body(patchAs(admin,"/announcements/"+id+"/publish",null)).get("status").asText());
        db.update("update system_announcements set scheduled_at=? where id=?",LocalDateTime.now(ZoneOffset.UTC).minusDays(1),id);
        announcements.process(id);announcements.process(id);
        assertEquals("PUBLISHED",db.queryForObject("select status from system_announcements where id=?",String.class,id));
        assertEquals(1,count("select count(*) from notifications where user_id=? and resource_type='SYSTEM' and resource_id=?",recipient.user().getId(),id));
        db.update("update system_announcements set expires_at=? where id=?",LocalDateTime.now(ZoneOffset.UTC).minusDays(1),id);
        announcements.process(id);
        assertEquals("ARCHIVED",db.queryForObject("select status from system_announcements where id=?",String.class,id));
    }
    @Test @WithMockUser(roles="ADMIN") void rollbackRemovesActionAndAudit(){
        var admin=person(UserRole.ADMIN);var target=person(UserRole.USER);
        assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(s->{
            commands.accountStatus(admin.user().getId(),target.user().getId(),false,"Fictional reason");
            throw new IllegalStateException("Rollback test");
        }));
        assertTrue(users.findById(target.user().getId()).orElseThrow().isActive());
        assertEquals(0,count("select count(*) from admin_audit_logs where target_type='USER' and target_id=?",target.user().getId()));
    }
    @Test void auditReasonsRedactCredentialsAndNoMutationMethods(){
        String safe=AdminAuditService.safe("Bearer eyJabc.def.ghi password=hidden user@example.test");
        assertFalse(safe.contains("hidden"));assertFalse(safe.contains("@example.test"));assertFalse(safe.contains("eyJabc"));
        assertEquals(Set.of("save"),Arrays.stream(AdminAuditRepository.class.getDeclaredMethods()).map(m->m.getName()).collect(java.util.stream.Collectors.toSet()));
    }
}

