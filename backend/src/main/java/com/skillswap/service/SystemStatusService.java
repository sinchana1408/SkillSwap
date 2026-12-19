package com.skillswap.service;

import com.skillswap.dto.SystemStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class SystemStatusService {
    private final JdbcTemplate jdbc;

    public SystemStatusService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public SystemStatus getStatus() {
        jdbc.queryForObject("SELECT 1", Integer.class);
        return new SystemStatus("SkillSwap", "UP");
    }
}
