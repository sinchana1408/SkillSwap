package com.skillswap.repository;

import com.skillswap.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, UserRole> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select r from Role r where r.name = :name")
    java.util.Optional<Role> lockRole(@org.springframework.data.repository.query.Param("name") UserRole name);
}

