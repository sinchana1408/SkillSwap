package com.skillswap;

import com.skillswap.service.SystemStatusService;
import com.skillswap.util.EmailNormalizer;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SystemStatusServiceTest {
    @Test void checksDatabaseBeforeReportingStatus() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        assertEquals("UP", new SystemStatusService(jdbc).getStatus().status());
        verify(jdbc).queryForObject("SELECT 1", Integer.class);
    }

    @Test void normalizesEmailConsistently() {
        assertEquals("learner@example.org", EmailNormalizer.normalize(" Learner@Example.org "));
    }
}
