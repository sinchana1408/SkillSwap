package com.skillswap.dto;
import com.skillswap.entity.SafetyReport;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.*;

public final class AdminDtos {
    private AdminDtos() {}
    public record Reason(@NotBlank @Size(max=500) String reason) {}
    public record Catalog(@NotBlank @Size(max=100) String name,@NotBlank @Size(max=1000) String description,Long categoryId) {}
    public record Status(@NotNull Boolean active) {}
    public record Assignment(@NotNull @Positive Long adminId) {}
    public record Notes(@NotBlank @Size(max=2000) String notes) {}
    public record Resolution(@NotNull SafetyReport.Action action,@NotBlank @Size(max=500) String reason) {}
    public record Announcement(@NotBlank @Size(max=120) String title,@NotBlank @Size(max=1000) String message,
            @NotNull Audience audience,LocalDateTime scheduledAt,LocalDateTime expiresAt) {}
    public enum Audience { ALL, USERS, ADMINS }
    public record Window(java.time.LocalDate from,java.time.LocalDate until) {
        public LocalDateTime start(){return from.atStartOfDay();}
        public LocalDateTime end(){return until.atStartOfDay();}
    }
    public record Bucket(String label,long count) {}
    public record Analytics(String from,String until,Map<String,List<Bucket>> series) {}
    public record Dashboard(String from,String until,Map<String,Long> counts) {}
}

