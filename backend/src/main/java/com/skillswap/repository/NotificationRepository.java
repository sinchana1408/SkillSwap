package com.skillswap.repository;
import com.skillswap.entity.Notification;
import java.util.Optional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
public interface NotificationRepository extends JpaRepository<Notification,Long> {
    @EntityGraph(attributePaths={"exchange","session"}) Page<Notification> findByUserId(Long userId,Pageable pageable);
    @EntityGraph(attributePaths={"exchange","session"}) Optional<Notification> findByIdAndUserId(Long id,Long userId);
    boolean existsByUserIdAndDedupeKey(Long userId,String key);
    long countByUserIdAndReadAtIsNullAndDismissedAtIsNull(Long userId);
    @EntityGraph(attributePaths={"exchange","session"})
    @Query("select n from Notification n where n.user.id=:id and n.dismissedAt is null and (:type is null or n.type=:type) and (:read is null or (:read=true and n.readAt is not null) or (:read=false and n.readAt is null))")
    Page<Notification> inbox(@Param("id") Long id,@Param("type") String type,@Param("read") Boolean read,Pageable page);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select n from Notification n where n.id=:id and n.user.id=:user and n.dismissedAt is null")
    Optional<Notification> lockOwned(@Param("id") Long id,@Param("user") Long user);
    @Modifying @Query("update Notification n set n.readAt=:time where n.user.id=:id and n.readAt is null and n.dismissedAt is null")
    int readAll(@Param("id") Long id,@Param("time") java.time.LocalDateTime time);
}
