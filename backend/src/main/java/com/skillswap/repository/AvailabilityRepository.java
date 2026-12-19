package com.skillswap.repository;
import com.skillswap.entity.Availability;
import com.skillswap.matching.AvailabilityRow;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface AvailabilityRepository extends JpaRepository<Availability,Long> {
    List<Availability> findByUserIdOrderByDayOfWeekAscStartTimeAsc(Long userId);
    Optional<Availability> findByIdAndUserId(Long id,Long userId);
    @Query("select new com.skillswap.matching.AvailabilityRow(a.user.id,a.dayOfWeek,a.startTime,a.endTime) from Availability a where a.user.id in :ids")
    List<AvailabilityRow> intervalsForUsers(@Param("ids") Collection<Long> ids);
}
