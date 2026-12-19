package com.skillswap.repository;
import com.skillswap.entity.*;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
public interface LearningSessionRepository extends JpaRepository<LearningSession,Long>, JpaSpecificationExecutor<LearningSession> {
    @Query("select s.id from LearningSession s where (s.status=com.skillswap.entity.SessionStatus.CONFIRMED or (s.status=com.skillswap.entity.SessionStatus.PROPOSED and s.confirmedAt is not null)) and s.startsAt>:now and s.startsAt<=:until order by s.id")
    List<Long> reminderCandidates(@Param("now") LocalDateTime now,@Param("until") LocalDateTime until);
    @Query("select count(s) from LearningSession s join s.exchange e where s.status=com.skillswap.entity.SessionStatus.COMPLETED and (e.sender.id=:id or e.receiver.id=:id)")
    long completedCount(@Param("id") Long id);
    @EntityGraph(attributePaths={"exchange","teacher","learner","skill"})
    @Query("""
        select s from LearningSession s where s.status=com.skillswap.entity.SessionStatus.COMPLETED
        and s.teacherCompletedAt is not null and s.learnerCompletedAt is not null and s.skill is not null
        and (s.teacher.id=:id or s.learner.id=:id)
        and s.teacher.id not in :excluded and s.learner.id not in :excluded
        and not exists (select r.id from Review r where r.session=s and r.author.id=:id)
        """)
    org.springframework.data.domain.Page<LearningSession> eligibleReviews(@Param("id") Long id,@Param("excluded") Collection<Long> excluded,org.springframework.data.domain.Pageable page);
    @Query("select e.sender.id, e.receiver.id, count(s) from LearningSession s join s.exchange e where s.status= com.skillswap.entity.SessionStatus.COMPLETED and (e.sender.id in :ids or e.receiver.id in :ids) group by e.sender.id,e.receiver.id")
    List<Object[]> completedStats(@Param("ids") Collection<Long> ids);
    @Query("select s.exchange.id from LearningSession s where s.id=:id")
    Optional<Long> exchangeId(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from LearningSession s where s.id=:id")
    Optional<LearningSession> lockById(@Param("id") Long id);
    Optional<LearningSession> findByProposerIdAndProposalKey(Long proposerId,String proposalKey);
    Optional<LearningSession> findByProposerIdAndProposalKeyIsNullAndProposalFingerprint(Long proposerId,String fingerprint);
    @Override @EntityGraph(attributePaths={"exchange","exchange.sender","exchange.receiver","proposer","teacher","learner","skill"})
    org.springframework.data.domain.Page<LearningSession> findAll(org.springframework.data.jpa.domain.Specification<LearningSession> spec,
        org.springframework.data.domain.Pageable pageable);
    @Query("""
        select count(s) from LearningSession s join s.exchange e
        where s.id <> :excluded and s.startsAt < :end and s.endsAt > :start
        and (e.sender.id in :users or e.receiver.id in :users)
        and (s.status=com.skillswap.entity.SessionStatus.CONFIRMED or
          (s.status=com.skillswap.entity.SessionStatus.PROPOSED and exists
           (select r.id from SessionReschedule r where r.pendingSessionId=s.id)))
        """)
    long conflicts(@Param("users") Collection<Long> users,@Param("start") LocalDateTime start,
        @Param("end") LocalDateTime end,@Param("excluded") Long excluded);
    @Query("""
        select s from LearningSession s join s.exchange e where
        (e.sender.id in :users or e.receiver.id in :users) and s.startsAt < :end and s.endsAt > :start
        and (s.status=com.skillswap.entity.SessionStatus.CONFIRMED or
          (s.status=com.skillswap.entity.SessionStatus.PROPOSED and exists
           (select r.id from SessionReschedule r where r.pendingSessionId=s.id)))
        """)
    List<LearningSession> reserved(@Param("users") Collection<Long> users,@Param("start") LocalDateTime start,
        @Param("end") LocalDateTime end);
    List<LearningSession> findByExchangeIdOrderByStartsAtAscIdAsc(Long exchangeId);
    long countByExchangeIdAndStatusIn(Long exchangeId,Collection<SessionStatus> statuses);
    long countByExchangeIdAndStatusAndTeacherIdAndLearnerId(Long exchangeId,SessionStatus status,Long teacher,Long learner);
}

