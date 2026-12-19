package com.skillswap;
import com.skillswap.entity.*;
import com.skillswap.repository.*;
import db.migration.V5__local_availability_times;
import java.time.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @ActiveProfiles("test") @Transactional
class AvailabilityStorageIntegrationTest {
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired AvailabilityRepository availability;
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource source;
    @Test void wallTimesRoundTripAndLegacyEncodingCanBeConverted() throws Exception {
        String suffix=java.util.UUID.randomUUID().toString().replace("-","").substring(0,12);
        User u=users.saveAndFlush(new User(suffix+"@example.test","u_"+suffix,"!disabled-test!","Example",null,"Asia/Kolkata",
            roles.findById(UserRole.USER).orElseThrow()));
        Availability a=availability.saveAndFlush(new Availability(u,DayOfWeek.MONDAY,LocalTime.of(9,0),LocalTime.of(11,0)));
        assertEquals(LocalTime.of(9,0),jdbc.queryForObject("select start_time from weekly_availability where id=?",LocalTime.class,a.getId()));
        assertEquals(LocalTime.of(11,0),availability.intervalsForUsers(java.util.List.of(u.getId())).get(0).end());
        jdbc.update("insert into weekly_availability(user_id,day_of_week,start_time,end_time) values (?,?,?,?)",
            u.getId(),"TUESDAY","03:30:00","05:30:00");
        jdbc.update("insert into weekly_availability(user_id,day_of_week,start_time,end_time) values (?,?,?,?)",
            u.getId(),"TUESDAY","09:00:00","10:00:00");
        long id=jdbc.queryForObject("select id from weekly_availability where user_id=? and day_of_week='TUESDAY' and start_time='03:30:00'",Long.class,u.getId());
        // Isolate the conversion to the legacy row by temporarily using the public conversion helper.
        // Other rows are converted only within this test transaction and rolled back.
        assertTrue(V5__local_availability_times.convert(DataSourceUtils.getConnection(source),ZoneId.of("Asia/Kolkata"))>=1);
        assertEquals(LocalTime.of(9,0),jdbc.queryForObject("select start_time from weekly_availability where id=?",LocalTime.class,id));
        assertEquals(LocalTime.of(11,0),jdbc.queryForObject("select end_time from weekly_availability where id=?",LocalTime.class,id));
        assertEquals(1,jdbc.queryForObject("select count(*) from weekly_availability where user_id=? and day_of_week='TUESDAY' and start_time='14:30:00'",Integer.class,u.getId()));
    }
}

