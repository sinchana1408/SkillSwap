package com.skillswap.repository;
import com.skillswap.entity.UserBlock;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface UserBlockRepository extends JpaRepository<UserBlock,Long> {
    Optional<UserBlock> findByBlockerIdAndBlockedId(Long blocker,Long blocked);
    boolean existsByBlockerIdAndBlockedId(Long blocker,Long blocked);
    @Query("select case when b.blocker.id=:id then b.blocked.id else b.blocker.id end from UserBlock b where b.blocker.id=:id or b.blocked.id=:id")
    List<Long> related(@Param("id") Long id);
    @EntityGraph(attributePaths="blocked") List<UserBlock> findByBlockerIdOrderByCreatedAtDesc(Long id);
}
