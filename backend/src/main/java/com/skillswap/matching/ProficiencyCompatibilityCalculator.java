package com.skillswap.matching;
import com.skillswap.entity.*;
import java.util.*;
import org.springframework.stereotype.Component;
@Component
public class ProficiencyCompatibilityCalculator {
    private final SkillCompatibilityCalculator skills;
    public ProficiencyCompatibilityCalculator(SkillCompatibilityCalculator skills) { this.skills=skills; }
    public double pair(Proficiency teacher,Proficiency current,Proficiency desired) {
        if(teacher==null || current==null) return 0;
        int t=teacher.ordinal()+1, c=current.ordinal()+1, d=desired==null?Math.min(4,c+1):desired.ordinal()+1;
        if(d<=c) return t>=c?1:0;
        return Math.max(0,Math.min(1,(double)(t-c)/(d-c)));
    }
    public double calculate(Collection<SkillFact> current,Collection<SkillFact> candidate) {
        var myLearn=skills.index(current,SkillType.LEARN); var myTeach=skills.index(current,SkillType.TEACH);
        var theirTeach=skills.index(candidate,SkillType.TEACH); var theirLearn=skills.index(candidate,SkillType.LEARN);
        double f=0,r=0;
        for(var learner:myLearn.values()) {
            var teacher=theirTeach.get(learner.id());
            if(teacher!=null) f+=pair(teacher.current(),learner.current(),learner.desired());
        }
        for(var learner:theirLearn.values()) {
            var teacher=myTeach.get(learner.id());
            if(teacher!=null) r+=pair(teacher.current(),learner.current(),learner.desired());
        }
        return .5*(myLearn.isEmpty()?0:f/myLearn.size())+.5*(theirLearn.isEmpty()?0:r/theirLearn.size());
    }
}
