package com.skillswap.repository;
import com.skillswap.entity.Skill;
import java.util.Optional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface SkillRepository extends JpaRepository<Skill,Long> {
    Optional<Skill> findByNormalizedName(String name);
    @Query(value="select s from Skill s join fetch s.category c where s.active=true and c.active=true and (:category is null or c.id=:category) and (:q='' or s.normalizedName like concat('%', :q, '%') escape '!')",
      countQuery="select count(s) from Skill s join s.category c where s.active=true and c.active=true and (:category is null or c.id=:category) and (:q='' or s.normalizedName like concat('%', :q, '%') escape '!')")
    Page<Skill> search(@Param("q") String q,@Param("category") Long category,Pageable pageable);
    @Query("select s from Skill s join fetch s.category c where s.id=:id and s.active=true and c.active=true")
    Optional<Skill> findActive(@Param("id") Long id);
}
