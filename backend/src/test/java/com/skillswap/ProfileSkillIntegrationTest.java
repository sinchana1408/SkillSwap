package com.skillswap;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillswap.entity.*;
import com.skillswap.repository.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class ProfileSkillIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired CategoryRepository categories;
    @Autowired SkillRepository skills;
    @Autowired ExchangeRequestRepository exchanges;
    @Autowired LearningSessionRepository sessions;
    @Autowired ReviewRepository reviews;
    private String suffix() { return UUID.randomUUID().toString().replace("-","").substring(0,10); }
    private User user() {
        String s=suffix();
        return users.saveAndFlush(new User(s+"@example.test","u_"+s,"!disabled-test!","Example "+s,null,"UTC",
            roles.findById(UserRole.USER).orElseThrow()));
    }
    private Skill skill() {
        var category=categories.findByActiveTrueOrderByNameAsc().get(0);
        return skills.saveAndFlush(new Skill("Catalog "+suffix(),category));
    }
    private RequestPostProcessor auth(User u) {
        return jwt().jwt(j->j.subject(u.getId().toString()))
            .authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }
    private ResultActions write(MockHttpServletRequestBuilder request,User u,Object body) throws Exception {
        request.with(auth(u)).with(csrf());
        if(body!=null) request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        return mvc.perform(request);
    }
    private Map<String,Object> teach(Skill s) {
        return Map.of("skillId",s.getId(),"type","TEACH","currentProficiency","ADVANCED","experienceDescription","Built examples","yearsExperience",3);
    }
    private Map<String,Object> learn(Skill s) {
        return Map.of("skillId",s.getId(),"type","LEARN","currentProficiency","BEGINNER",
            "desiredProficiency","INTERMEDIATE","learningObjective","Build a small project");
    }
    @Test void profileUpdateAndPublicPrivacy() throws Exception {
        User u=user(), viewer=user();
        write(put("/api/users/me"),u,Map.of("displayName","Example Updated","username","updated_"+suffix(),
            "bio","A fictional learner","timezone","Asia/Kolkata","languages",List.of("en","kn"),
            "preferredLearningMode","ONLINE")).andExpect(status().isOk())
            .andExpect(jsonPath("$.profileCompletionPercentage").isNumber()).andExpect(jsonPath("$.timezone").value("Asia/Kolkata"));
        mvc.perform(get("/api/users/me").with(auth(u))).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(u.getEmail()));
        mvc.perform(get("/api/users/"+u.getId()).with(auth(viewer))).andExpect(status().isOk())
            .andExpect(jsonPath("$.email").doesNotExist()).andExpect(jsonPath("$.timezone").doesNotExist())
            .andExpect(jsonPath("$.passwordHash").doesNotExist()).andExpect(jsonPath("$.languages.length()").value(2));
        write(put("/api/users/me"),u,Map.of("displayName","Example","timezone","Invalid/Zone")).andExpect(status().isBadRequest());
        write(put("/api/users/me"),u,Map.of("displayName","Example","timezone","UTC","languages",List.of("invalid_tag")))
            .andExpect(status().isBadRequest());
    }
    @Test void catalogSearchCategoryAndPagination() throws Exception {
        User u=user(); Skill s=skill(); String name=s.getName();
        mvc.perform(get("/api/categories").with(auth(u))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(13));
        mvc.perform(get("/api/categories/"+s.getCategory().getId()).with(auth(u))).andExpect(status().isOk());
        mvc.perform(get("/api/skills").param("q",name.toUpperCase(Locale.ROOT)).param("categoryId",s.getCategory().getId().toString())
            .param("size","1").with(auth(u))).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].id").value(s.getId().intValue()));
        mvc.perform(get("/api/skills").param("q","%").with(auth(u))).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/skills").param("sort","passwordHash").with(auth(u))).andExpect(status().isBadRequest());
    }
    @Test void assignmentLifecycleAndOwnership() throws Exception {
        User u=user(), other=user(); Skill s=skill();
        write(post("/api/users/me/skills"),u,teach(s)).andExpect(status().isCreated());
        write(post("/api/users/me/skills"),u,learn(s)).andExpect(status().isCreated());
        write(post("/api/users/me/skills"),u,teach(s)).andExpect(status().isConflict());
        String id=s.getId()+"-TEACH";
        mvc.perform(get("/api/users/me/skills").param("type","TEACH").with(auth(u))).andExpect(status().isOk())
            .andExpect(jsonPath("$[0].currentProficiency").value("ADVANCED"));
        var edited=new HashMap<>(teach(s)); edited.put("currentProficiency","EXPERT");
        write(put("/api/users/me/skills/"+id),other,edited).andExpect(status().isNotFound());
        write(delete("/api/users/me/skills/"+id),other,null).andExpect(status().isNotFound());
        write(put("/api/users/me/skills/"+id),u,edited).andExpect(status().isOk()).andExpect(jsonPath("$.currentProficiency").value("EXPERT"));
        write(delete("/api/users/me/skills/"+id),u,null).andExpect(status().isNoContent());
        mvc.perform(get("/api/users/me/skills").with(auth(u))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        var invalid=new HashMap<>(teach(s)); invalid.put("currentProficiency","MASTER");
        write(post("/api/users/me/skills"),u,invalid).andExpect(status().isBadRequest());
        var blank=new HashMap<>(learn(s)); blank.put("learningObjective"," ");
        write(post("/api/users/me/skills"),u,blank).andExpect(status().isBadRequest());
    }
    @Test void inactiveSkillCannotBeAssigned() throws Exception {
        User u=user(); Skill s=skill(); s.setActive(false); skills.saveAndFlush(s);
        write(post("/api/users/me/skills"),u,teach(s)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/skills/"+s.getId()).with(auth(u))).andExpect(status().isNotFound());
    }
    @Test void availabilityValidationAndOwnership() throws Exception {
        User u=user(), other=user();
        var monday=Map.of("dayOfWeek","MONDAY","startTime","09:00","endTime","10:00");
        String body=write(post("/api/users/me/availability"),u,monday).andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        long id=json.readTree(body).get("id").asLong();
        write(post("/api/users/me/availability"),u,Map.of("dayOfWeek","MONDAY","startTime","09:30","endTime","11:00"))
            .andExpect(status().isConflict());
        write(post("/api/users/me/availability"),u,Map.of("dayOfWeek","MONDAY","startTime","10:00","endTime","11:00"))
            .andExpect(status().isCreated());
        write(post("/api/users/me/availability"),u,Map.of("dayOfWeek","TUESDAY","startTime","11:00","endTime","10:00"))
            .andExpect(status().isBadRequest());
        write(put("/api/users/me/availability/"+id),other,monday).andExpect(status().isNotFound());
        write(put("/api/users/me/availability/"+id),u,Map.of("dayOfWeek","WEDNESDAY","startTime","09:00","endTime","10:00"))
            .andExpect(status().isOk());
        write(delete("/api/users/me/availability/"+id),u,null).andExpect(status().isNoContent());
    }
    @Test void discoveryFiltersAndExcludesInactiveAccounts() throws Exception {
        User a=user(), b=user(), viewer=user(); Skill s=skill();
        write(post("/api/users/me/skills"),a,teach(s)).andExpect(status().isCreated());
        write(post("/api/users/me/skills"),b,learn(s)).andExpect(status().isCreated());
        mvc.perform(get("/api/users/search").param("teachingSkill",s.getName().toLowerCase(Locale.ROOT))
            .param("proficiency","ADVANCED").param("categoryId",s.getCategory().getId().toString()).param("size","1").with(auth(viewer)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].id").value(a.getId().intValue())).andExpect(jsonPath("$.content[0].email").doesNotExist());
        mvc.perform(get("/api/users/search").param("learningSkill",s.getName()).with(auth(viewer)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(b.getId().intValue()));
        a.setActive(false); users.saveAndFlush(a);
        mvc.perform(get("/api/users/search").param("teachingSkill",s.getName()).with(auth(viewer)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/users/"+a.getId()).with(auth(viewer))).andExpect(status().isNotFound());
        mvc.perform(get("/api/users/search").param("q",viewer.getUsername()).param("page","0").param("size","1").with(auth(viewer)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
    }
    @Test void ratingsAndSessionsComeFromRecords() throws Exception {
        User a=user(), b=user(); Skill s=skill();
        var exchange=exchanges.saveAndFlush(new ExchangeRequest(a,b,s,s));
        var now=LocalDateTime.now(ZoneOffset.UTC);
        var session=new LearningSession(exchange,a,a,b,s,s.getName(),"Practice","Learning",now.minusHours(1),now,60,"UTC",false);
        session.confirm(now); session.confirmCompletion(a.getId(),now); session.confirmCompletion(b.getId(),now);
        sessions.saveAndFlush(session);
        reviews.saveAndFlush(new Review(session,b,a,ReviewerRole.LEARNER,
            new Review.ReviewInput(4,4,4,4,4,Set.of(FeedbackCategory.CLEAR_EXPLANATIONS))));
        mvc.perform(get("/api/users/"+a.getId()).with(auth(b))).andExpect(status().isOk())
            .andExpect(jsonPath("$.averageRating").value(4.0)).andExpect(jsonPath("$.totalReviewCount").value(1))
            .andExpect(jsonPath("$.completedSessionCount").value(1));
        mvc.perform(get("/api/users/search").param("q",a.getUsername()).param("minRating","4").with(auth(b)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
    }
    @Test void endpointsRequireAuthentication() throws Exception {
        for(String path:List.of("/api/users/me","/api/users/search","/api/categories","/api/skills","/api/users/me/skills","/api/users/me/availability"))
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
    }
}

