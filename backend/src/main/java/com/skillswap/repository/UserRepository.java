package com.skillswap.repository;

import com.skillswap.entity.*;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface UserRepository extends JpaRepository<User, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<User> {
    @EntityGraph(attributePaths = "role") Optional<User> findByEmail(String email);
    @EntityGraph(attributePaths = "role") @Query("select u from User u where u.id = :id")
    Optional<User> findWithRoleById(@Param("id") Long id);
    Optional<User> findByUsername(String username);
    @Query("select distinct u from User u left join fetch u.languages where u.id in :ids") java.util.List<User> findWithLanguages(@Param("ids") java.util.Collection<Long> ids);
    boolean existsByIdAndActiveTrue(Long id);
    boolean existsByEmail(String email);
    boolean existsByUsername(String username);
    long countByActiveTrueAndRoleName(UserRole name);
    org.springframework.data.domain.Page<User> findByActiveTrueOrderByIdAsc(org.springframework.data.domain.Pageable page);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select u from User u where u.id = :id")
    Optional<User> lockById(@Param("id") Long id);
    @Query("select new com.skillswap.matching.MatchUser(u.id,u.username,u.displayName,u.bio,u.timezone,u.preferredLearningMode) from User u where u.id in :ids and u.active=true")
    java.util.List<com.skillswap.matching.MatchUser> matchUsers(@Param("ids") java.util.Collection<Long> ids);
}




