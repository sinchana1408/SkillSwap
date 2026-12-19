package com.skillswap.dto;
import com.skillswap.entity.*;
public record SkillView(String id,Long skillId,String skillName,Long categoryId,SkillType type,Proficiency currentProficiency,
    String experienceDescription,Integer yearsExperience,Proficiency desiredProficiency,String learningObjective,boolean active) {}
