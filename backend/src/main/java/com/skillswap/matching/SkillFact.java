package com.skillswap.matching;
import com.skillswap.entity.*;
public record SkillFact(Long id,String name,Long categoryId,SkillType type,Proficiency current,Proficiency desired) {}
