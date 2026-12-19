package com.skillswap.service;
import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.exception.*;
import com.skillswap.repository.*;
import java.util.*;
import java.util.stream.*;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SkillManagementService {
    private final UserRepository users; private final SkillRepository catalog;
    private final CategoryRepository categories; private final UserSkillRepository assignments;
    public SkillManagementService(UserRepository users,SkillRepository catalog,CategoryRepository categories,UserSkillRepository assignments) {
        this.users=users; this.catalog=catalog; this.categories=categories; this.assignments=assignments;
    }
    private User lock(long id) { return users.lockById(id).filter(User::isActive).orElseThrow(AuthException::new); }
    private static CatalogCategory category(Category c) { return new CatalogCategory(c.getId(),c.getName(),c.getDescription(),c.isActive()); }
    private static CatalogSkill skill(Skill s) { return new CatalogSkill(s.getId(),s.getName(),category(s.getCategory()),s.getDescription(),s.isActive(),s.getCreatedAt()); }
    @Transactional(readOnly=true) public List<CatalogCategory> categories() {
        return categories.findByActiveTrueOrderByNameAsc().stream().map(SkillManagementService::category).toList();
    }
    @Transactional(readOnly=true) public CatalogCategory category(long id) {
        return category(categories.findByIdAndActiveTrue(id).orElseThrow(EntityNotFoundException::new));
    }
    @Transactional(readOnly=true) public PageResponse<CatalogSkill> catalog(String q,Long category,PageParameters page) {
        String query=DiscoveryService.likeTerm(q);
        var results=catalog.search(query,category,page.toPageRequest(Set.of("id","name","createdAt"))).map(SkillManagementService::skill);
        return PageResponse.from(results);
    }
    @Transactional(readOnly=true) public CatalogSkill catalogSkill(long id) {
        return skill(catalog.findActive(id).orElseThrow(EntityNotFoundException::new));
    }
    @Transactional(readOnly=true) public List<SkillView> mine(long userId,SkillType type) {
        return assignments.findForUsers(List.of(userId)).stream().filter(s->type==null || s.getId().getType()==type)
            .map(ProfileAssembler::skill).sorted(Comparator.comparing(SkillView::skillName)).toList();
    }
    private static void validate(SkillAssignment req) {
        if(req.type()==SkillType.TEACH && (req.experienceDescription()==null || req.experienceDescription().isBlank()))
            throw new InvalidRequestException("Teaching experience description is required.");
        if(req.type()==SkillType.LEARN && (req.desiredProficiency()==null || req.learningObjective()==null || req.learningObjective().isBlank()))
            throw new InvalidRequestException("Desired proficiency and learning objective are required.");
        if(req.type()==SkillType.TEACH && (req.desiredProficiency()!=null || req.learningObjective()!=null))
            throw new InvalidRequestException("Learning fields are only available for learning skills.");
        if(req.type()==SkillType.LEARN && (req.experienceDescription()!=null || req.yearsExperience()!=null))
            throw new InvalidRequestException("Experience fields are only available for teaching skills.");
    }
    @Transactional public SkillView add(long userId,SkillAssignment req) {
        validate(req); User u=lock(userId);
        Skill s=catalog.findActive(req.skillId()).orElseThrow(()->new InvalidRequestException("Skill is unavailable."));
        var key=new UserSkillId(userId,s.getId(),req.type());
        if(assignments.existsById(key)) throw new ResourceConflictException("This skill is already assigned with that type.");
        UserSkill us=new UserSkill(u,s,req.type(),req.currentProficiency().value());
        us.update(req.currentProficiency(),req.experienceDescription(),req.yearsExperience(),req.desiredProficiency(),req.learningObjective());
        return ProfileAssembler.skill(assignments.saveAndFlush(us));
    }
    private UserSkillId key(long userId,String id) {
        try {
            String[] parts=id.split("-",2);
            if(parts.length!=2) throw new IllegalArgumentException();
            long skill=Long.parseLong(parts[0]); if(skill<=0) throw new IllegalArgumentException();
            return new UserSkillId(userId,skill,SkillType.valueOf(parts[1]));
        } catch(RuntimeException e) { throw new EntityNotFoundException(); }
    }
    @Transactional public SkillView edit(long userId,String id,SkillAssignment req) {
        lock(userId); validate(req); var key=key(userId,id);
        if(!key.getSkillId().equals(req.skillId()) || key.getType()!=req.type())
            throw new InvalidRequestException("Skill and type cannot be changed.");
        UserSkill us=assignments.findById(key).orElseThrow(EntityNotFoundException::new);
        us.update(req.currentProficiency(),req.experienceDescription(),req.yearsExperience(),req.desiredProficiency(),req.learningObjective());
        return ProfileAssembler.skill(us);
    }
    @Transactional public void remove(long userId,String id) {
        lock(userId); UserSkill us=assignments.findById(key(userId,id)).orElseThrow(EntityNotFoundException::new);
        assignments.delete(us);
    }
}
