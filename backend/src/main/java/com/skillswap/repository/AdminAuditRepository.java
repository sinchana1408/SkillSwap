package com.skillswap.repository;
import com.skillswap.entity.AdminAuditLog;
import org.springframework.data.repository.Repository;
// Deliberately exposes no update or delete methods.
public interface AdminAuditRepository extends Repository<AdminAuditLog,Long> {
    AdminAuditLog save(AdminAuditLog entry);
}

