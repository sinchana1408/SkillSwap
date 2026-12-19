package com.skillswap.repository;
import com.skillswap.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface SafetyReportRepository extends JpaRepository<SafetyReport,Long> {
    boolean existsByReporterIdAndTargetAndTargetId(Long reporter,SafetyReport.Target target,Long id);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select r from SafetyReport r where r.id=:id")
    java.util.Optional<SafetyReport> lockById(@org.springframework.data.repository.query.Param("id") Long id);
}
