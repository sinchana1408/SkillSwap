package com.skillswap.repository;
import com.skillswap.entity.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface SessionRescheduleRepository extends JpaRepository<SessionReschedule,Long> {
    Optional<SessionReschedule> findByPendingSessionId(Long id);
    List<SessionReschedule> findBySessionIdOrderByCreatedAtAscIdAsc(Long id);
    @Query("select r from SessionReschedule r where r.session.id in :ids order by r.createdAt,r.id")
    List<SessionReschedule> forSessions(@Param("ids") Collection<Long> ids);
}

