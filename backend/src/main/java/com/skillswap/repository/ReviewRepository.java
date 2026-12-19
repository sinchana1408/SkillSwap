package com.skillswap.repository;
import com.skillswap.entity.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
public interface ReviewRepository extends JpaRepository<Review,Long> {
    String ELIGIBLE=" r.status=com.skillswap.entity.ReviewStatus.PUBLISHED and r.session.status=com.skillswap.entity.SessionStatus.COMPLETED and r.session.teacherCompletedAt is not null and r.session.learnerCompletedAt is not null ";
    @Query("select r.recipient.id, avg(r.rating), count(r) from Review r where "+ELIGIBLE+" and r.recipient.id in :ids group by r.recipient.id")
    List<Object[]> stats(@Param("ids") Collection<Long> ids);
    @Query("select count(r), avg(r.rating), sum(case when r.rating=5 then 1 else 0 end), sum(case when r.rating=4 then 1 else 0 end), sum(case when r.rating=3 then 1 else 0 end), sum(case when r.rating=2 then 1 else 0 end), sum(case when r.rating=1 then 1 else 0 end), avg(r.knowledge), avg(r.communication), avg(r.punctuality), avg(r.teaching) from Review r where "+ELIGIBLE+" and r.recipient.id=:id")
    List<Object[]> summary(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select r from Review r where r.id=:id")
    Optional<Review> lockById(@Param("id") Long id);
    boolean existsBySessionIdAndAuthorId(Long sessionId,Long authorId);
    @EntityGraph(attributePaths={"author","recipient","skill","session","exchange"})
    @Query("select r from Review r left join r.skill sk where r.author.id=:id and (:rating is null or r.rating=:rating) and (:skill is null or sk.id=:skill)")
    Page<Review> submitted(@Param("id") Long id,@Param("rating") Integer rating,@Param("skill") Long skill,Pageable page);
    @EntityGraph(attributePaths={"author","recipient","skill","session","exchange"})
    @Query("select r from Review r where r.recipient.id=:id and "+ELIGIBLE+" and (:rating is null or r.rating=:rating) and (:skill is null or r.skill.id=:skill)")
    Page<Review> received(@Param("id") Long id,@Param("rating") Integer rating,@Param("skill") Long skill,Pageable page);
    @EntityGraph(attributePaths={"author","recipient","skill","session","exchange"})
    @Query("select r from Review r where r.recipient.id=:id and r.author.id not in :excluded and "+ELIGIBLE+" and (:rating is null or r.rating=:rating) and (:skill is null or r.skill.id=:skill)")
    Page<Review> published(@Param("id") Long id,@Param("excluded") Collection<Long> excluded,@Param("rating") Integer rating,@Param("skill") Long skill,Pageable page);
}
