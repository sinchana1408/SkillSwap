package com.skillswap;
import com.skillswap.entity.*;
import io.micrometer.core.instrument.*;
import jakarta.persistence.EntityManagerFactory;
import java.sql.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Explicit opt-in only. The URL guard prevents writing to any other database. */
@EnabledIfSystemProperty(named="skillswap.benchmark",matches="true")
@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:skillswap_match_benchmark;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
    "spring.datasource.username=sa","spring.datasource.password=",
    "spring.jpa.properties.hibernate.generate_statistics=true",
    "spring.jpa.properties.hibernate.session.events.log=false"
})
@AutoConfigureMockMvc @ActiveProfiles("test")
class MatchingBenchmark {
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource source;
    @Autowired EntityManagerFactory emf;
    @Autowired MeterRegistry meters;
    @Autowired MockMvc mvc;
    private long skill(String name) {
        Long cat=jdbc.queryForObject("select min(id) from categories",Long.class);
        jdbc.update("insert into skills(name,category_id,description) values (?,?,?)",name,cat,"Benchmark fixture");
        return jdbc.queryForObject("select id from skills where name=?",Long.class,name);
    }
    private void seedUser(String username) {
        jdbc.update("insert into users(email,username,password_hash,display_name,timezone,role) values (?,?,?,?,?,?)",
            username+"@example.test",username,"!disabled-benchmark!","Benchmark "+username,"UTC","USER");
    }
    private long id(String username) { return jdbc.queryForObject("select id from users where username=?",Long.class,username); }
    private void addCandidates(int from,int to,long python,long java,long other) {
        List<Object[]> people=new ArrayList<>();
        for(int i=from;i<to;i++) {
            String u=String.format(Locale.ROOT,"bench_u_%05d",i);
            people.add(new Object[]{u+"@example.test",u,"!disabled-benchmark!","Benchmark "+u,"UTC","USER"});
        }
        jdbc.batchUpdate("insert into users(email,username,password_hash,display_name,timezone,role) values (?,?,?,?,?,?)",people);
        Map<String,Long> ids=new HashMap<>();
        jdbc.query("select id,username from users where username like 'bench_u_%'",rs->{ids.put(rs.getString(2),rs.getLong(1));});
        List<Object[]> assignments=new ArrayList<>(), slots=new ArrayList<>();
        for(int i=from;i<to;i++) {
            long id=ids.get(String.format(Locale.ROOT,"bench_u_%05d",i));
            assignments.add(new Object[]{id,i%3==0?other:python,"TEACH",4});
            assignments.add(new Object[]{id,i%2==0?java:other,"LEARN",1});
            slots.add(new Object[]{id,"MONDAY",Time.valueOf("09:00:00"),Time.valueOf("11:00:00")});
        }
        jdbc.batchUpdate("insert into user_skills(user_id,skill_id,direction,proficiency) values (?,?,?,?)",assignments);
        jdbc.batchUpdate("insert into weekly_availability(user_id,day_of_week,start_time,end_time) values (?,?,?,?)",slots);
    }
    private void request(long me) throws Exception {
        mvc.perform(get("/api/matches").param("size","20")
            .with(jwt().jwt(j->j.subject(Long.toString(me))).authorities(new SimpleGrantedAuthority("ROLE_USER"))))
            .andExpect(status().isOk());
    }
    private double timer(String name) { return meters.get(name).timer().totalTime(TimeUnit.MILLISECONDS); }
    private long heap() { Runtime r=Runtime.getRuntime(); return r.totalMemory()-r.freeMemory(); }
    @Test void measureIsolatedSyntheticWorkload() throws Exception {
        try(Connection c=source.getConnection()) {
            assertTrue(c.getMetaData().getURL().startsWith("jdbc:h2:mem:skillswap_match_benchmark"),
                "Benchmark must use its dedicated in-memory database");
        }
        long python=skill("Benchmark Python"), java=skill("Benchmark Java"), other=skill("Benchmark Other");
        seedUser("bench_owner"); long me=id("bench_owner");
        jdbc.update("insert into user_skills(user_id,skill_id,direction,proficiency) values (?,?,?,?)",me,python,"LEARN",1);
        jdbc.update("insert into user_skills(user_id,skill_id,direction,proficiency) values (?,?,?,?)",me,java,"TEACH",4);
        jdbc.update("insert into weekly_availability(user_id,day_of_week,start_time,end_time) values (?,?,?,?)",
            me,"MONDAY",Time.valueOf("10:00:00"),Time.valueOf("12:00:00"));
        var stats=emf.unwrap(SessionFactory.class).getStatistics();
        int previous=0;
        for(int size:new int[]{100,1000,10000}) {
            addCandidates(previous,size,python,java,other); previous=size;
            request(me);
            for(int run=1;run<=3;run++) {
                stats.clear();
                double sel=timer("skillswap.match.candidate.selection"), scoring=timer("skillswap.match.scoring");
                long memory=heap(), start=System.nanoTime(); request(me);
                double total=(System.nanoTime()-start)/1_000_000.0;
                System.out.printf(Locale.ROOT,
                    "MATCH_BENCHMARK users=%d run=%d selection_ms=%.2f scoring_ms=%.2f api_ms=%.2f sql=%d heap_delta_bytes=%d%n",
                    size,run,timer("skillswap.match.candidate.selection")-sel,timer("skillswap.match.scoring")-scoring,
                    total,stats.getPrepareStatementCount(),heap()-memory);
            }
        }
    }
}
