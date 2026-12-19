package com.skillswap.repository;
import com.skillswap.entity.SystemAnnouncement;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface SystemAnnouncementRepository extends JpaRepository<SystemAnnouncement,Long> {
    Optional<SystemAnnouncement> findByAuthorIdAndRequestKey(Long authorId,String key);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from SystemAnnouncement a where a.id=:id")
    Optional<SystemAnnouncement> lockById(@org.springframework.data.repository.query.Param("id") Long id);
    @org.springframework.data.jpa.repository.Query("select a.id from SystemAnnouncement a where a.status=com.skillswap.entity.SystemAnnouncement.Status.SCHEDULED and a.scheduledAt<=:now or a.status=com.skillswap.entity.SystemAnnouncement.Status.PUBLISHED and a.expiresAt<=:now order by a.id")
    java.util.List<Long> due(@org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now,org.springframework.data.domain.Pageable page);
}
