package com.skillswap.repository;

import com.skillswap.entity.*;
import java.util.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import org.springframework.data.repository.query.Param;

public interface ExchangeRequestRepository extends JpaRepository<ExchangeRequest, Long>, JpaSpecificationExecutor<ExchangeRequest> {
    @Override
    @EntityGraph(attributePaths={"sender","receiver","offeredSkill","requestedSkill"})
    Page<ExchangeRequest> findAll(org.springframework.data.jpa.domain.Specification<ExchangeRequest> spec, Pageable pageable);

    @EntityGraph(attributePaths={"sender","receiver","offeredSkill","requestedSkill"})
    @Query("select e from ExchangeRequest e where e.id=:id")
    Optional<ExchangeRequest> detailed(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from ExchangeRequest e where e.id=:id")
    Optional<ExchangeRequest> lockById(@Param("id") Long id);

    boolean existsByActiveKey(String activeKey);
    long countByReceiverIdAndStatus(Long receiverId, ExchangeStatus status);
    long countBySenderIdAndStatus(Long senderId, ExchangeStatus status);

    @EntityGraph(attributePaths={"sender","receiver","offeredSkill","requestedSkill"})
    @Query("""
        select e from ExchangeRequest e where e.status in (com.skillswap.entity.ExchangeStatus.PENDING, com.skillswap.entity.ExchangeStatus.ACCEPTED)
        and ((e.sender.id=:me and e.receiver.id in :others) or (e.receiver.id=:me and e.sender.id in :others))
        """)
    List<ExchangeRequest> activeRelationships(@Param("me") Long me, @Param("others") Collection<Long> others);
}

