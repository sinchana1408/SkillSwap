package com.skillswap;

import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.junit.jupiter.api.Assertions.*;

class FlywayUpgradeTest {
    @Test void upgradesExistingPhaseOneData() {
        String url = "jdbc:h2:mem:upgrade_" + UUID.randomUUID().toString().replace("-", "") +
            ";MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE";
        Flyway.configure().dataSource(url, "", "").target("1").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(url, "", ""));
        jdbc.update("INSERT INTO users (email,password_hash,display_name,timezone,role) VALUES (?,?,?,?,?)",
            "one@example.test", "!disabled-test-account!", "One", "UTC", "USER");
        jdbc.update("INSERT INTO users (email,password_hash,display_name,timezone,role) VALUES (?,?,?,?,?)",
            "two@example.test", "!disabled-test-account!", "Two", "UTC", "ADMIN");
        jdbc.update("INSERT INTO skills (name) VALUES ('Legacy')");
        jdbc.update("INSERT INTO exchange_requests (sender_id,receiver_id,offered_skill_id,requested_skill_id) VALUES (1,2,1,1)");
        jdbc.update("INSERT INTO reviews (exchange_id,author_id,recipient_id,rating,comment) VALUES (1,1,2,4,'Legacy review')");
        jdbc.update("INSERT INTO learning_sessions (exchange_id,starts_at,ends_at,status) VALUES (1, CURRENT_TIMESTAMP, DATEADD('HOUR',1,CURRENT_TIMESTAMP), 'SCHEDULED')");
        Flyway flyway = Flyway.configure().dataSource(url, "", "").load();
        assertEquals(10, flyway.migrate().migrationsExecuted);
        assertTrue(flyway.validateWithResult().validationSuccessful);
        assertEquals("Legacy", jdbc.queryForObject("SELECT offered_skill_name FROM exchange_requests WHERE id=1", String.class));
        assertEquals("1:2:1:1", jdbc.queryForObject("SELECT active_key FROM exchange_requests WHERE id=1", String.class));
        assertEquals("CONFIRMED", jdbc.queryForObject("SELECT status FROM learning_sessions WHERE id=1", String.class));
        assertEquals("Uncategorized", jdbc.queryForObject(
            "SELECT c.name FROM categories c JOIN skills s ON s.category_id=c.id WHERE s.id=1", String.class));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM roles", Integer.class));
        assertEquals("HIDDEN",jdbc.queryForObject("SELECT moderation_status FROM reviews WHERE id=1",String.class));
        assertEquals("Legacy review",jdbc.queryForObject("SELECT comment FROM reviews WHERE id=1 AND exchange_id=1 AND author_id=1 AND recipient_id=2",String.class));
        assertNull(jdbc.queryForObject("SELECT session_id FROM reviews WHERE id=1",Long.class));
    }
    @Test void migratesLegacyAvailabilityWithExplicitSourceZone() {
        String url="jdbc:h2:mem:availability_upgrade_"+UUID.randomUUID().toString().replace("-", "")+
            ";MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE";
        Flyway.configure().dataSource(url,"","").target("4").load().migrate();
        JdbcTemplate jdbc=new JdbcTemplate(new DriverManagerDataSource(url,"", ""));
        jdbc.update("insert into users(email,username,password_hash,display_name,timezone,role) values (?,?,?,?,?,?)",
            "legacy@example.test","legacy_user","!disabled-test!","Legacy","Asia/Kolkata","USER");
        jdbc.update("insert into weekly_availability(user_id,day_of_week,start_time,end_time) values (1,'MONDAY','03:30:00','05:30:00')");
        String key="skillswap.legacy-availability-zone", previous=System.getProperty(key);
        try {
            System.setProperty(key,"Asia/Kolkata");
            assertEquals(7,Flyway.configure().dataSource(url,"", "").load().migrate().migrationsExecuted);
            assertEquals(java.time.LocalTime.of(9,0),jdbc.queryForObject("select start_time from weekly_availability where id=1",java.time.LocalTime.class));
            assertEquals(java.time.LocalTime.of(11,0),jdbc.queryForObject("select end_time from weekly_availability where id=1",java.time.LocalTime.class));
        } finally { if(previous==null) System.clearProperty(key); else System.setProperty(key,previous); }
    }
}




