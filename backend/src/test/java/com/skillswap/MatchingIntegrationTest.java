package com.skillswap;
import com.fasterxml.jackson.databind.*;
import com.skillswap.entity.*;
import com.skillswap.repository.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class MatchingIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired CategoryRepository categories;
    @Autowired SkillRepository skills;
    @Autowired UserSkillRepository assignments;
    @Autowired AvailabilityRepository availability;
    @Autowired ExchangeRequestRepository exchanges;
    @Autowired LearningSessionRepository sessions;
    @Autowired ReviewRepository reviews;
    private String suffix() { return UUID.randomUUID().toString().replace("-","").substring(0,10); }
    private User user() {
        String s=suffix();
        return users.saveAndFlush(new User(s+"@example.test","u_"+s,"!disabled-test!","Example "+s,null,"UTC",
            roles.findById(UserRole.USER).orElseThrow()));
    }
    private Skill skill(String name,Category category) { return skills.saveAndFlush(new Skill(name+" "+suffix(),category)); }
    private void assign(User u,Skill s,SkillType type,int current,Integer desired) {
        UserSkill us=new UserSkill(u,s,type,current);
        us.update(Proficiency.fromValue(current),type==SkillType.TEACH?"Example":null,null,
            desired==null?null:Proficiency.fromValue(desired),type==SkillType.LEARN?"Example":null);
        assignments.saveAndFlush(us);
    }
    private void slot(User u,DayOfWeek day,int start,int end) {
        availability.saveAndFlush(new Availability(u,day,LocalTime.of(start,0),LocalTime.of(end,0)));
    }
    private RequestPostProcessor auth(User u) {
        return jwt().jwt(j->j.subject(u.getId().toString())).authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }
    private JsonNode list(User u,String... params) throws Exception {
        var req=get("/api/matches").with(auth(u));
        for(int i=0;i<params.length;i+=2) req.param(params[i],params[i+1]);
        return json.readTree(mvc.perform(req).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }
    @Test void realRankingFiltersPrivacyAndChanges() throws Exception {
        var category=categories.findByActiveTrueOrderByNameAsc().get(0);
        var otherCategory=categories.findByActiveTrueOrderByNameAsc().get(1);
        Skill java=skill("Java",category), python=skill("Python",otherCategory), design=skill("Design",category), music=skill("Music",category);
        User a=user(),b=user(),c=user(),d=user(),inactive=user();
        assign(a,java,SkillType.TEACH,4,null); assign(a,python,SkillType.LEARN,1,2);
        assign(b,python,SkillType.TEACH,4,null); assign(b,java,SkillType.LEARN,1,2);
        assign(c,python,SkillType.TEACH,4,null); assign(c,design,SkillType.LEARN,1,2);
        assign(d,music,SkillType.TEACH,4,null); assign(inactive,python,SkillType.TEACH,4,null);
        inactive.setActive(false); users.saveAndFlush(inactive);
        slot(a,DayOfWeek.MONDAY,9,11); slot(b,DayOfWeek.MONDAY,10,12);
        JsonNode data=list(a);
        assertEquals(2,data.get("totalElements").asInt());
        JsonNode first=data.get("content").get(0), second=data.get("content").get(1);
        assertEquals(b.getId().longValue(),first.get("userId").asLong());
        assertEquals("MUTUAL_MATCH",first.get("matchType").asText());
        assertEquals("ONE_WAY_MATCH",second.get("matchType").asText());
        assertEquals(c.getId().longValue(),second.get("userId").asLong());
        assertEquals(88.33,first.get("score").asDouble(),1e-8);
        assertEquals(1.0/3,first.at("/breakdown/availability").asDouble(),1e-8);
        assertEquals(240,first.at("/commonAvailability/overlapMinutes").asLong());
        assertFalse(first.has("email")); assertFalse(first.has("timezone")); assertFalse(first.has("availability"));
        assertFalse(first.at("/commonAvailability").has("timezone"));
        assertEquals(1,list(a,"matchType","MUTUAL_MATCH").get("totalElements").asInt());
        assertEquals(1,list(a,"minScore","80").get("totalElements").asInt());
        assertEquals(0,list(a,"minScore","100").get("totalElements").asInt());
        assertEquals(2,list(a,"skillId",python.getId().toString(),"categoryId",otherCategory.getId().toString()).get("totalElements").asInt());
        assertEquals(0,list(a,"skillId",python.getId().toString(),"categoryId",category.getId().toString()).get("totalElements").asInt());
        assertEquals(0,list(a,"matchType","NO_MATCH").get("totalElements").asInt());
        assertEquals(2,list(a,"learningMode","ONLINE").get("totalElements").asInt());
        mvc.perform(get("/api/matches")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/matches/"+a.getId()).with(auth(a))).andExpect(status().isNotFound());
        mvc.perform(get("/api/matches/"+d.getId()).with(auth(a))).andExpect(status().isNotFound());
        mvc.perform(get("/api/matches/"+inactive.getId()).with(auth(a))).andExpect(status().isNotFound());
        mvc.perform(get("/api/matches/"+b.getId()).with(auth(a))).andExpect(status().isOk())
            .andExpect(jsonPath("$.matchType").value("MUTUAL_MATCH")).andExpect(jsonPath("$.email").doesNotExist());
        mvc.perform(get("/api/matches").param("minScore","101").with(auth(a))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/matches").param("page","1001").with(auth(a))).andExpect(status().isBadRequest());
        availability.findByUserIdOrderByDayOfWeekAscStartTimeAsc(b.getId()).get(0)
            .update(DayOfWeek.FRIDAY,LocalTime.of(10,0),LocalTime.of(12,0));
        assertEquals(0,mvcScore(a,b,"availability"),1e-9);
        assignments.deleteById(new UserSkillId(b.getId(),java.getId(),SkillType.LEARN));
        assertEquals("ONE_WAY_MATCH",detail(a,b).get("matchType").asText());
    }
    private JsonNode detail(User a,User b) throws Exception {
        return json.readTree(mvc.perform(get("/api/matches/"+b.getId()).with(auth(a))).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString());
    }
    private double mvcScore(User a,User b,String component) throws Exception { return detail(a,b).at("/breakdown/"+component).asDouble(); }
    @Test void globalPaginationAcrossCandidateBatchesAndStableTies() throws Exception {
        var cat=categories.findByActiveTrueOrderByNameAsc().get(0);
        Skill python=skill("Python",cat), java=skill("Java",cat);
        User a=user(); assign(a,python,SkillType.LEARN,1,2); assign(a,java,SkillType.TEACH,4,null);
        List<User> oneWay=new ArrayList<>();
        for(int i=0;i<132;i++) {
            User u=user(); oneWay.add(u); assign(u,python,SkillType.TEACH,4,null);
        }
        User mutual=user(); assign(mutual,python,SkillType.TEACH,4,null); assign(mutual,java,SkillType.LEARN,1,2);
        JsonNode first=list(a,"size","1","page","0"), second=list(a,"size","1","page","1"),
            last=list(a,"size","1","page","132");
        assertEquals(133,first.get("totalElements").asInt());
        assertEquals(mutual.getId().longValue(),first.at("/content/0/userId").asLong());
        assertEquals(oneWay.get(0).getId().longValue(),second.at("/content/0/userId").asLong());
        assertEquals(oneWay.get(131).getId().longValue(),last.at("/content/0/userId").asLong());
        assertEquals(second,list(a,"size","1","page","1"));
    }
    @Test void qualityUsesRealRecordsAndInactiveSkillsAreIgnored() throws Exception {
        var cat=categories.findByActiveTrueOrderByNameAsc().get(0);
        Skill s=skill("Data",cat), t=skill("Other",cat);
        User a=user(), b=user();
        assign(a,s,SkillType.LEARN,1,2); assign(b,s,SkillType.TEACH,4,null);
        assign(a,t,SkillType.TEACH,4,null); assign(b,t,SkillType.LEARN,1,2);
        assertEquals(.5,mvcScore(a,b,"quality"),1e-9);
        var exchange=exchanges.saveAndFlush(new ExchangeRequest(a,b,s,t));
        var now=LocalDateTime.now(ZoneOffset.UTC);
        var session=new LearningSession(exchange,b,b,a,s,s.getName(),"Practice","Learning",now.minusHours(1),now,60,"UTC",false);
        session.confirm(now); session.confirmCompletion(a.getId(),now); session.confirmCompletion(b.getId(),now);
        sessions.saveAndFlush(session);
        reviews.saveAndFlush(new Review(session,a,b,ReviewerRole.LEARNER,
            new Review.ReviewInput(5,5,5,5,5,Set.of(FeedbackCategory.CLEAR_EXPLANATIONS))));
        assertTrue(mvcScore(a,b,"quality")>.5);
        s.setActive(false); skills.saveAndFlush(s);
        assertEquals("ONE_WAY_MATCH",detail(a,b).get("matchType").asText());
        t.setActive(false); skills.saveAndFlush(t);
        assertEquals(0,list(a).get("totalElements").asInt());
    }
}

