package com.skillswap;

import com.fasterxml.jackson.databind.*;
import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.exception.*;
import com.skillswap.repository.*;
import com.skillswap.service.*;
import jakarta.persistence.EntityNotFoundException;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class ExchangeIntegrationTest {
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired CategoryRepository categories;
    @Autowired SkillRepository catalog;
    @Autowired UserSkillRepository skills;
    @Autowired ExchangeRequestRepository exchanges;
    @Autowired NotificationRepository notifications;
    @Autowired ExchangeService service;
    @Autowired ExchangeNotificationService notices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired javax.sql.DataSource dataSource;
    @Autowired org.springframework.core.env.Environment environment;

    record Fixture(User a,User b,User c,User d,Skill java,Skill python,Skill design) {
        ExchangeRequestCreate ab() { return new ExchangeRequestCreate(b.getId(),java.getId(),python.getId(),"Hello"); }
        ExchangeRequestCreate ba() { return new ExchangeRequestCreate(a.getId(),python.getId(),java.getId(),null); }
    }
    String suffix() { return UUID.randomUUID().toString().replace("-","").substring(0,10); }
    User user() {
        String s=suffix();
        return users.saveAndFlush(new User(s+"@example.test","u_"+s,"!disabled-test!","Example "+s,null,"UTC",
            roles.findById(UserRole.USER).orElseThrow()));
    }
    Skill skill(String name,Category c) { return catalog.saveAndFlush(new Skill(name+" "+suffix(),c)); }
    void assign(User u,Skill s,SkillType type) {
        var us=new UserSkill(u,s,type,2);
        us.update(Proficiency.fromValue(2),type==SkillType.TEACH?"Example":null,null,
            type==SkillType.LEARN?Proficiency.fromValue(3):null,type==SkillType.LEARN?"Practice":null);
        skills.saveAndFlush(us);
    }
    Fixture fixture() {
        var c=categories.findByActiveTrueOrderByNameAsc().get(0);
        Skill java=skill("Java",c), python=skill("Python",c), design=skill("Design",c);
        User a=user(),b=user(),other=user(),d=user();
        assign(a,java,SkillType.TEACH); assign(a,python,SkillType.LEARN);
        assign(b,python,SkillType.TEACH); assign(b,java,SkillType.LEARN);
        assign(other,python,SkillType.TEACH); assign(other,design,SkillType.LEARN);
        return new Fixture(a,b,other,d,java,python,design);
    }
    RequestPostProcessor auth(User u) {
        return jwt().jwt(j->j.subject(u.getId().toString())).authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }
    @Test void configuredDatabaseIsActuallyUsed() throws Exception {
        String url=environment.getRequiredProperty("spring.datasource.url");
        try(var connection=dataSource.getConnection()) {
            String product=connection.getMetaData().getDatabaseProductName();
            if(url.startsWith("jdbc:mysql:")) assertEquals("MySQL",product);
            else if(url.startsWith("jdbc:h2:")) assertEquals("H2",product);
            else fail("Unexpected database URL scheme");
        }
    }
    @Test void creationValidationAndDuplicateHistory() {
        var f=fixture();
        assertThrows(InvalidRequestException.class,()->service.create(f.a.getId(),new ExchangeRequestCreate(f.a.getId(),f.java.getId(),f.python.getId(),null)));
        assertThrows(EntityNotFoundException.class,()->service.create(f.a.getId(),new ExchangeRequestCreate(Long.MAX_VALUE,f.java.getId(),f.python.getId(),null)));
        assertThrows(InvalidRequestException.class,()->service.create(f.a.getId(),new ExchangeRequestCreate(f.b.getId(),f.python.getId(),f.python.getId(),null)));
        assertThrows(InvalidRequestException.class,()->service.create(f.a.getId(),new ExchangeRequestCreate(f.b.getId(),f.java.getId(),f.java.getId(),null)));
        assertThrows(InvalidRequestException.class,()->service.create(f.a.getId(),new ExchangeRequestCreate(f.c.getId(),f.java.getId(),f.python.getId(),null)));
        f.design.setActive(false); catalog.saveAndFlush(f.design);
        assertThrows(InvalidRequestException.class,()->service.create(f.a.getId(),new ExchangeRequestCreate(f.b.getId(),f.java.getId(),f.design.getId(),null)));
        var created=service.create(f.a.getId(),f.ab());
        assertEquals(ExchangeStatus.PENDING,created.status());
        assertThrows(ResourceConflictException.class,()->service.create(f.a.getId(),f.ab()));
        assertThrows(ResourceConflictException.class,()->service.create(f.b.getId(),f.ba()));
        service.change(f.b.getId(),created.id(),ExchangeStatus.ACCEPTED,null);
        assertThrows(ResourceConflictException.class,()->service.create(f.a.getId(),f.ab()));
        skills.deleteById(new UserSkillId(f.a.getId(),f.java.getId(),SkillType.TEACH));
        jdbc.update("update skills set name=? where id=?","Renamed "+suffix(),f.java.getId());
        assertEquals(f.java.getName(),service.detail(f.b.getId(),created.id()).offeredSkill().name());
        assertEquals(ExchangeStatus.CANCELLED,service.change(f.a.getId(),created.id(),ExchangeStatus.CANCELLED,"Changed plans").status());
        assertThrows(ResourceConflictException.class,()->service.change(f.b.getId(),created.id(),ExchangeStatus.ACCEPTED,null));
    }
    @Test void inactiveAccountsAndAcceptanceRevalidation() {
        var f=fixture();
        f.b.setActive(false); users.saveAndFlush(f.b);
        assertThrows(InvalidRequestException.class,()->service.create(f.a.getId(),f.ab()));
        f.b.setActive(true); users.saveAndFlush(f.b);
        var e=service.create(f.a.getId(),f.ab());
        f.a.setActive(false); users.saveAndFlush(f.a);
        assertThrows(ResourceConflictException.class,()->service.change(f.b.getId(),e.id(),ExchangeStatus.ACCEPTED,null));
        f.a.setActive(true); users.saveAndFlush(f.a);
        skills.deleteById(new UserSkillId(f.b.getId(),f.java.getId(),SkillType.LEARN));
        assertThrows(ResourceConflictException.class,()->service.change(f.b.getId(),e.id(),ExchangeStatus.ACCEPTED,null));
        assertEquals(ExchangeStatus.PENDING,service.detail(f.a.getId(),e.id()).status());
        f.a.setActive(false); users.saveAndFlush(f.a);
        assertThrows(AuthException.class,()->service.create(f.a.getId(),f.ab()));
    }
    @Test void authorizationLifecycleNotificationsAndApiValidation() throws Exception {
        var f=fixture();
        String body=json.writeValueAsString(f.ab());
        mvc.perform(post("/api/exchanges").with(csrf()).contentType("application/json").content(body)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/exchanges").contentType("application/json").content(body)).andExpect(status().isForbidden());
        var response=mvc.perform(post("/api/exchanges").with(auth(f.a)).with(csrf()).contentType("application/json").content(body))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.sender.id").value(f.a.getId()))
            .andExpect(jsonPath("$.sender.email").doesNotExist()).andReturn();
        long id=json.readTree(response.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(get("/api/exchanges/"+id).with(auth(f.d))).andExpect(status().isNotFound());
        mvc.perform(patch("/api/exchanges/"+id+"/accept").with(auth(f.a)).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(patch("/api/exchanges/"+id+"/reject").with(auth(f.d)).with(csrf())).andExpect(status().isNotFound());
        var notice=notices.mine(f.b.getId(),0,20).content().get(0);
        assertEquals(id,notice.exchangeId()); assertEquals("EXCHANGE_RECEIVED",notice.type());
        assertThrows(EntityNotFoundException.class,()->notices.detail(f.d.getId(),notice.id()));
        mvc.perform(get("/api/notifications/"+notice.id()).with(auth(f.d))).andExpect(status().isNotFound());
        mvc.perform(patch("/api/exchanges/"+id+"/accept").with(auth(f.b)).with(csrf())).andExpect(status().isOk());
        mvc.perform(patch("/api/exchanges/"+id+"/accept").with(auth(f.b)).with(csrf())).andExpect(status().isConflict());
        assertEquals("EXCHANGE_ACCEPTED",notices.mine(f.a.getId(),0,20).content().get(0).type());
        mvc.perform(patch("/api/exchanges/"+id+"/cancel").with(auth(f.b)).with(csrf())
            .contentType("application/json").content("{\"reason\":\"Changed plans\"}")).andExpect(status().isOk());
        assertEquals(2,notices.mine(f.a.getId(),0,20).totalElements());
        mvc.perform(post("/api/exchanges").with(auth(f.a)).with(csrf()).contentType("application/json")
            .content("{\"receiverId\":"+f.b.getId()+",\"offeredSkillId\":"+f.java.getId()+",\"requestedSkillId\":"+f.python.getId()+",\"senderId\":"+f.d.getId()+"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/exchanges").with(auth(f.a)).with(csrf()).contentType("application/json")
            .content(json.writeValueAsString(new ExchangeRequestCreate(f.b.getId(),f.java.getId(),f.python.getId(),"x".repeat(1001)))))
            .andExpect(status().isBadRequest());
    }
    @Test void listingStatisticsRejectionAndCancellation() throws Exception {
        var f=fixture();
        var first=service.create(f.a.getId(),f.ab());
        assertEquals(1,service.statistics(f.a.getId()).outgoingPending());
        assertEquals(1,service.statistics(f.b.getId()).incomingPending());
        mvc.perform(get("/api/exchanges/incoming").param("status","PENDING").param("q","Java")
            .param("size","1").param("sort","updatedAt").with(auth(f.b)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/exchanges/outgoing").with(auth(f.b))).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(0));
        assertThrows(AccessDeniedException.class,()->service.change(f.b.getId(),first.id(),ExchangeStatus.CANCELLED,null));
        assertEquals(ExchangeStatus.REJECTED,service.change(f.b.getId(),first.id(),ExchangeStatus.REJECTED,null).status());
        assertEquals("EXCHANGE_REJECTED",notices.mine(f.a.getId(),0,20).content().get(0).type());
        var second=service.create(f.a.getId(),f.ab());
        assertEquals(ExchangeStatus.CANCELLED,service.change(f.a.getId(),second.id(),ExchangeStatus.CANCELLED,null).status());
        var third=service.create(f.a.getId(),f.ab());
        service.change(f.b.getId(),third.id(),ExchangeStatus.ACCEPTED,null);
        assertEquals(1,service.statistics(f.a.getId()).active());
        mvc.perform(get("/api/exchanges/active").with(auth(f.a))).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/exchanges/active").param("page","0").param("size","12").param("sort","createdAt")
            .param("direction","DESC").with(auth(f.b))).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].status").value("ACCEPTED"));
        mvc.perform(get("/api/exchanges/history").param("size","1").with(auth(f.a))).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/api/exchanges").param("sort","sender.email").with(auth(f.a))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/exchanges/relationships").param("userIds",f.b.getId().toString()).with(auth(f.a)))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].status").value("ACCEPTED"))
            .andExpect(jsonPath("$[0].offeredSkillId").value(f.java.getId()));
        service.change(f.b.getId(),third.id(),ExchangeStatus.CANCELLED,"Changed plans");
        assertEquals(0,service.statistics(f.a.getId()).active());
        assertThrows(ResourceConflictException.class,()->service.change(f.b.getId(),third.id(),ExchangeStatus.COMPLETED,null));
        assertThrows(ResourceConflictException.class,()->service.change(f.b.getId(),third.id(),ExchangeStatus.ACCEPTED,null));
        mvc.perform(get("/api/exchanges")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notifications").with(auth(f.d))).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(0));
    }
    @Test void rollbackRemovesRequestAndNotification() {
        var f=fixture();
        tx.executeWithoutResult(s -> {
            service.create(f.a.getId(),f.ab());
            assertEquals(1,service.statistics(f.a.getId()).outgoingPending());
            s.setRollbackOnly();
        });
        assertEquals(0,service.statistics(f.a.getId()).outgoingPending());
        assertEquals(0,notices.mine(f.b.getId(),0,20).totalElements());
    }
    @Test void databaseRejectsEquivalentActiveKeys() {
        var f=fixture();
        var created=service.create(f.a.getId(),f.ab());
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->exchanges.saveAndFlush(
            new ExchangeRequest(f.b,f.a,f.python,f.java)));
        assertEquals(ExchangeStatus.PENDING,service.detail(f.a.getId(),created.id()).status());
        service.change(f.a.getId(),created.id(),ExchangeStatus.CANCELLED,null);
        assertDoesNotThrow(()->service.create(f.b.getId(),f.ba()));
    }
    private List<String> race(Callable<?> first,Callable<?> second) throws Exception {
        ExecutorService pool=Executors.newFixedThreadPool(2);
        CountDownLatch ready=new CountDownLatch(2), start=new CountDownLatch(1);
        try {
            List<Future<String>> results=new ArrayList<>();
            for(Callable<?> call:List.of(first,second)) results.add(pool.submit(()->{
                ready.countDown(); start.await();
                try { call.call(); return "ok"; }
                catch(ResourceConflictException e) { return "conflict"; }
            }));
            assertTrue(ready.await(10,TimeUnit.SECONDS)); start.countDown();
            return List.of(results.get(0).get(30,TimeUnit.SECONDS),results.get(1).get(30,TimeUnit.SECONDS));
        } finally { start.countDown(); pool.shutdownNow(); }
    }
    @Test void concurrentReverseCreationAndConflictingTransitions() throws Exception {
        var f=fixture();
        var creation=race(()->service.create(f.a.getId(),f.ab()),()->service.create(f.b.getId(),f.ba()));
        assertEquals(1,Collections.frequency(creation,"ok"));
        assertEquals(1,Collections.frequency(creation,"conflict"));
        var list=service.list(f.a.getId(),"all",null,null,0,20,"createdAt",org.springframework.data.domain.Sort.Direction.DESC);
        assertEquals(1,list.totalElements());
        var e=list.content().get(0);
        long receiver=e.receiver().id();
        var changes=race(()->service.change(receiver,e.id(),ExchangeStatus.ACCEPTED,null),
            ()->service.change(receiver,e.id(),ExchangeStatus.REJECTED,null));
        assertEquals(1,Collections.frequency(changes,"ok"));
        assertEquals(1,Collections.frequency(changes,"conflict"));
        assertEquals(2,notices.mine(f.a.getId(),0,20).totalElements()+notices.mine(f.b.getId(),0,20).totalElements());
    }
}

