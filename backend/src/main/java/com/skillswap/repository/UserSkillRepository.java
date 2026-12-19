package com.skillswap.repository;
import com.skillswap.entity.*;
import java.util.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface UserSkillRepository extends JpaRepository<UserSkill,UserSkillId> {
    @Query("select us from UserSkill us join fetch us.skill s join fetch s.category where us.id.userId in :ids")
    List<UserSkill> findForUsers(@Param("ids") Collection<Long> ids);

    @Query("select us from UserSkill us join fetch us.skill s join fetch s.category c where us.id.userId in :ids and s.active=true and c.active=true")
    List<UserSkill> findActiveForUsers(@Param("ids") Collection<Long> ids);

    @Query("""
        select distinct us.id.userId from UserSkill us join us.user u join us.skill s join s.category c
        where us.id.userId > :after and u.active=true and u.id <> :me and s.active=true and c.active=true
          and u.preferredLearningMode in :modes
          and ((us.id.type=com.skillswap.entity.SkillType.TEACH and us.id.skillId in :learn)
            or (us.id.type=com.skillswap.entity.SkillType.LEARN and us.id.skillId in :teach))
          and (:category is null or c.id=:category) and (:skill is null or s.id=:skill)
        order by us.id.userId
        """)
    List<Long> candidateIds(@Param("me") Long me,@Param("after") Long after,@Param("learn") Collection<Long> learn,
        @Param("teach") Collection<Long> teach,@Param("category") Long category,@Param("skill") Long skill,
        @Param("modes") Collection<LearningMode> modes,Pageable limit);
    @Query("""
        select new com.skillswap.matching.SkillRow(us.id.userId,s.id,s.name,c.id,us.id.type,us.proficiency,us.desiredProficiency)
        from UserSkill us join us.skill s join s.category c
        where us.id.userId in :ids and s.active=true and c.active=true
        """)
    List<com.skillswap.matching.SkillRow> matchSkillsForUsers(@Param("ids") Collection<Long> ids);
}

