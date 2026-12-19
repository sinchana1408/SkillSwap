package com.skillswap.service;
import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.repository.*;
import com.skillswap.util.CoordinationText;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class ProfileAssembler {
    private final UserRepository users;
    private final UserSkillRepository skills;
    private final ReviewRepository reviews;
    private final LearningSessionRepository sessions;
    private final AvailabilityRepository availability;
    public ProfileAssembler(UserRepository users,UserSkillRepository skills,ReviewRepository reviews,
            LearningSessionRepository sessions,AvailabilityRepository availability) {
        this.users=users; this.skills=skills; this.reviews=reviews; this.sessions=sessions; this.availability=availability;
    }
    public static String initials(String name) {
        if(name==null || name.isBlank()) return "?";
        StringBuilder value=new StringBuilder();
        for(String part:name.strip().split("\\s+")) {
            if(value.codePointCount(0,value.length())>=2) break;
            value.appendCodePoint(Character.toUpperCase(part.codePointAt(0)));
        }
        return value.toString();
    }
    public static SkillView skill(UserSkill us) {
        var id=us.getId(); var s=us.getSkill();
        return new SkillView(id.getSkillId()+"-"+id.getType(),s.getId(),s.getName(),s.getCategory().getId(),id.getType(),
            us.getCurrentProficiency(),us.getExperienceDescription(),us.getYearsExperience(),us.getDesiredProficiency(),
            us.getLearningObjective(),s.isActive() && s.getCategory().isActive());
    }
    public static String publicName(String name,String username) {
        return name==null || CoordinationText.containsContactOrLocation(name)?username:name;
    }
    private static SkillView publicSkill(UserSkill us) {
        var s=skill(us);
        return new SkillView(s.id(),s.skillId(),s.skillName(),s.categoryId(),s.type(),s.currentProficiency(),
            null,s.yearsExperience(),s.desiredProficiency(),null,s.active());
    }
    public Map<Long,PublicProfile> publicProfiles(Collection<Long> ids) {
        if(ids.isEmpty()) return Map.of();
        var people=users.findWithLanguages(ids);
        Map<Long,List<SkillView>> allSkills=new HashMap<>();
        for(var us:skills.findForUsers(ids)) {
            if(us.getSkill().isActive() && us.getSkill().getCategory().isActive())
                allSkills.computeIfAbsent(us.getId().getUserId(), k->new ArrayList<>()).add(publicSkill(us));
        }
        Map<Long,Double> averages=new HashMap<>(); Map<Long,Long> counts=new HashMap<>(), completed=new HashMap<>();
        for(Object[] row:reviews.stats(ids)) {
            Long id=(Long)row[0]; averages.put(id,((Number)row[1]).doubleValue()); counts.put(id,((Number)row[2]).longValue());
        }
        for(Object[] row:sessions.completedStats(ids)) {
            Long a=(Long)row[0], b=(Long)row[1]; long n=((Number)row[2]).longValue();
            completed.merge(a,n,Long::sum); completed.merge(b,n,Long::sum);
        }
        Map<Long,PublicProfile> result=new HashMap<>();
        for(User u:people) {
            var list=allSkills.getOrDefault(u.getId(),List.of()).stream().sorted(Comparator.comparing(SkillView::skillName)).toList();
            String name=publicName(u.getDisplayName(),u.getUsername());
            result.put(u.getId(),new PublicProfile(u.getId(),u.getUsername(),name,CoordinationText.safeForDisplay(u.getBio()),initials(name),
                new TreeSet<>(u.getLanguages()),u.getPreferredLearningMode(),
                list.stream().filter(s->s.type()==SkillType.TEACH).toList(),
                list.stream().filter(s->s.type()==SkillType.LEARN).toList(),
                averages.get(u.getId()),counts.getOrDefault(u.getId(),0L),completed.getOrDefault(u.getId(),0L)));
        }
        return result;
    }
    public MyProfile mine(User u) {
        PublicProfile p=publicProfiles(List.of(u.getId())).get(u.getId());
        int total=0;
        if(!u.getDisplayName().isBlank()) total++;
        if(!u.getUsername().isBlank()) total++;
        if(u.getBio()!=null && !u.getBio().isBlank()) total++;
        if(!u.getLanguages().isEmpty()) total++;
        if(u.getTimezone()!=null && !u.getTimezone().isBlank()) total++;
        if(u.getPreferredLearningMode()!=null) total++;
        if(!p.teachingSkills().isEmpty()) total++;
        if(!p.learningSkills().isEmpty()) total++;
        if(!availability.findByUserIdOrderByDayOfWeekAscStartTimeAsc(u.getId()).isEmpty()) total++;
        return new MyProfile(u.getId(),u.getDisplayName(),u.getDisplayName(),u.getUsername(),u.getEmail(),u.getBio(),u.getTimezone(),
            p.languages(),u.getPreferredLearningMode(),p.avatarInitials(),p.averageRating(),p.totalReviewCount(),
            p.completedSessionCount(),Math.round(total*100f/9),List.of("ROLE_"+u.getRole().getName().name()));
    }
}
