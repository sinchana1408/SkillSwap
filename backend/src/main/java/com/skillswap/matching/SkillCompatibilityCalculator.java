package com.skillswap.matching;
import com.skillswap.entity.SkillType;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class SkillCompatibilityCalculator {
    public record Result(double forward,double reverse,List<SkillFact> matchedTeaching,List<SkillFact> matchedLearning) {
        public MatchType type() {
            if(!matchedTeaching.isEmpty() && !matchedLearning.isEmpty()) return MatchType.MUTUAL_MATCH;
            if(!matchedTeaching.isEmpty() || !matchedLearning.isEmpty()) return MatchType.ONE_WAY_MATCH;
            return MatchType.NO_MATCH;
        }
        public int relevantCount() { return matchedTeaching.size()+matchedLearning.size(); }
    }
    public Map<Long,SkillFact> index(Collection<SkillFact> skills,SkillType type) {
        Map<Long,SkillFact> result=new TreeMap<>();
        for(var s:skills) if(s.type()==type) result.putIfAbsent(s.id(),s);
        return result;
    }
    public Result calculate(Collection<SkillFact> current,Collection<SkillFact> candidate) {
        var myLearn=index(current,SkillType.LEARN); var myTeach=index(current,SkillType.TEACH);
        var theirTeach=index(candidate,SkillType.TEACH); var theirLearn=index(candidate,SkillType.LEARN);
        var forward=theirTeach.keySet().stream().filter(myLearn::containsKey).map(theirTeach::get).toList();
        var reverse=theirLearn.keySet().stream().filter(myTeach::containsKey).map(theirLearn::get).toList();
        return new Result(myLearn.isEmpty()?0:(double)forward.size()/myLearn.size(),
            theirLearn.isEmpty()?0:(double)reverse.size()/theirLearn.size(),forward,reverse);
    }
}
