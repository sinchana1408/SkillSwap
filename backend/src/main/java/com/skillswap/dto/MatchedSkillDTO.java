package com.skillswap.dto;
import com.skillswap.entity.*;
public record MatchedSkillDTO(Long skillId,String name,Long categoryId,SkillType type,Proficiency currentProficiency,
                              Proficiency desiredProficiency) {}
