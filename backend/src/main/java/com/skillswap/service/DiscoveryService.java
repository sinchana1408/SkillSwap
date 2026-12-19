package com.skillswap.service;
import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.repository.UserRepository;
import jakarta.persistence.criteria.*;
import java.util.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DiscoveryService {
    private final UserRepository users; private final ProfileAssembler assembler; private final SafetyService safety;
    public DiscoveryService(UserRepository users,ProfileAssembler assembler,SafetyService safety) { this.users=users; this.assembler=assembler; this.safety=safety; }
    public static String likeTerm(String text) {
        return text==null?"":text.strip().toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_");
    }
    private static Predicate skillExists(Root<User> root,CriteriaQuery<?> query,CriteriaBuilder cb,
            SkillType type,String name,Long category,Proficiency level) {
        Subquery<Long> sub=query.subquery(Long.class); Root<UserSkill> us=sub.from(UserSkill.class);
        Join<UserSkill,Skill> s=us.join("skill"); Join<Skill,Category> c=s.join("category");
        List<Predicate> conditions=new ArrayList<>();
        conditions.add(cb.equal(us.get("id").get("userId"),root.get("id")));
        conditions.add(cb.isTrue(s.get("active"))); conditions.add(cb.isTrue(c.get("active")));
        if(type!=null) conditions.add(cb.equal(us.get("id").get("type"),type));
        if(name!=null && !name.isBlank()) conditions.add(cb.like(s.get("normalizedName"),"%"+likeTerm(name)+"%",'!'));
        if(category!=null) conditions.add(cb.equal(c.get("id"),category));
        if(level!=null) {
            if(level==Proficiency.INTERMEDIATE) conditions.add(us.get("proficiency").in(2,3));
            else conditions.add(cb.equal(us.get("proficiency"),level.value()));
        }
        sub.select(us.get("id").get("userId")).where(conditions.toArray(Predicate[]::new));
        return cb.exists(sub);
    }
    @Transactional(readOnly=true)
    public PageResponse<PublicProfile> search(long actor,String q,String teach,String learn,Long category,Proficiency level,
            String language,LearningMode mode,Double minRating,PageParameters page) {
        String lang=language==null || language.isBlank()?null:ProfileService.language(language);
        var excluded=safety.excluded(actor);
        Specification<User> spec=(root,query,cb)->{
            List<Predicate> filters=new ArrayList<>(); filters.add(cb.isTrue(root.get("active")));
            filters.add(cb.not(root.get("id").in(excluded)));
            if(q!=null && !q.isBlank()) {
                String term="%"+likeTerm(q)+"%";
                filters.add(cb.or(cb.like(cb.lower(root.get("username")),term,'!'),cb.like(cb.lower(root.get("displayName")),term,'!')));
            }
            if(teach!=null && !teach.isBlank()) filters.add(skillExists(root,query,cb,SkillType.TEACH,teach,category,level));
            if(learn!=null && !learn.isBlank()) filters.add(skillExists(root,query,cb,SkillType.LEARN,learn,category,level));
            if((teach==null || teach.isBlank()) && (learn==null || learn.isBlank()) && (category!=null || level!=null))
                filters.add(skillExists(root,query,cb,null,null,category,level));
            if(lang!=null) {
                Subquery<Long> sub=query.subquery(Long.class); Root<User> u=sub.from(User.class);
                SetJoin<User,String> l=u.joinSet("languages");
                sub.select(u.get("id")).where(cb.equal(u.get("id"),root.get("id")),cb.equal(l,lang)); filters.add(cb.exists(sub));
            }
            if(mode!=null) filters.add(cb.equal(root.get("preferredLearningMode"),mode));
            if(minRating!=null && minRating>0) {
                Subquery<Double> sub=query.subquery(Double.class); Root<Review> r=sub.from(Review.class);
                var session=r.join("session");
                sub.select(cb.avg(r.get("rating"))).where(cb.equal(r.get("recipient").get("id"),root.get("id")),
                    cb.equal(r.get("status"),ReviewStatus.PUBLISHED),cb.equal(session.get("status"),SessionStatus.COMPLETED),
                    cb.isNotNull(session.get("teacherCompletedAt")),cb.isNotNull(session.get("learnerCompletedAt")));
                filters.add(cb.ge(sub,minRating));
            }
            return cb.and(filters.toArray(Predicate[]::new));
        };
        var result=users.findAll(spec,page.toPageRequest(Set.of("id","username","displayName","createdAt")));
        var ids=result.getContent().stream().map(User::getId).toList(); var profiles=assembler.publicProfiles(ids);
        return new PageResponse<>(ids.stream().map(profiles::get).toList(),result.getNumber(),result.getSize(),
            result.getTotalElements(),result.getTotalPages());
    }
}
