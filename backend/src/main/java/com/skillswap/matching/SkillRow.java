package com.skillswap.matching;
import com.skillswap.entity.*;
public record SkillRow(Long userId,Long skillId,String name,Long categoryId,SkillType type,int current,Integer desired) {
    public SkillFact fact() {
        return new SkillFact(skillId,name,categoryId,type,Proficiency.fromValue(current),
            desired==null?null:Proficiency.fromValue(desired));
    }
}
