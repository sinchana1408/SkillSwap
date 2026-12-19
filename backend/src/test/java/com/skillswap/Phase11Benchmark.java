package com.skillswap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillswap.repository.UserRepository;
import com.skillswap.dto.SessionProposalRequest;
import com.skillswap.service.JwtTokenService;
import com.zaxxer.hikari.HikariDataSource;
import java.lang.management.ManagementFactory;
import java.math.BigDecimal;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

/** Runs only through verify-mysql.ps1 against a newly provisioned disposable database. */
@EnabledIfSystemProperty(named="skillswap.phase11", matches="true")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties={
    "spring.jpa.open-in-view=false", "app.security.bcrypt-strength=12",
    "app.security.auth-requests-per-minute=10000", "app.security.exchange-requests-per-minute=10000",
    "app.security.read-requests-per-minute=10000",
    "app.reminders.enabled=false"
})
@ActiveProfiles("test")
class Phase11Benchmark {
    @Autowired JdbcTemplate db;
    @Autowired DataSource source;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired JwtTokenService jwt;
    @Autowired PasswordEncoder passwords;
    @Autowired ConfigurableApplicationContext context;
    @LocalServerPort int port;
    private HttpClient http;
    private String csrf;
    private String owner, partner, admin, password;
    private long ownerId, partnerId, javaId, pythonId, exchangeId;
    private final Map<String,Object> results = new LinkedHashMap<>();
    private final Map<String,String> fingerprints = new TreeMap<>();
    private static final int WARMUP=3, SAMPLES=7;

    private record Sql(long count, double ms) {
        Sql minus(Sql b) {return new Sql(count-b.count,ms-b.ms);}
    }
    private Sql sql() {
        return db.queryForObject("""
            select coalesce(sum(COUNT_STAR),0), coalesce(sum(SUM_TIMER_WAIT),0)
            from performance_schema.events_statements_summary_by_digest
            where SCHEMA_NAME=database() and DIGEST_TEXT not like '%events_statements_summary_by_digest%'
            """,(r,n)->new Sql(r.getLong(1),r.getBigDecimal(2).divide(new BigDecimal("1000000000")).doubleValue()));
    }
    private HttpResponse<String> request(String method,String path,String token,Object body) throws Exception {
        var b=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).timeout(Duration.ofSeconds(60));
        if(token!=null)b.header("Authorization","Bearer "+token);
        if(!method.equals("GET")) {
            assertNotNull(csrf,"CSRF cookie required");
            b.header("Cookie","XSRF-TOKEN="+csrf).header("X-XSRF-TOKEN",csrf).header("Content-Type","application/json");
        }
        b.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        var response=http.send(b.build(),HttpResponse.BodyHandlers.ofString());
        if(path.equals("/api/auth/csrf"))csrf=response.headers().allValues("Set-Cookie").stream()
            .filter(v->v.startsWith("XSRF-TOKEN=")).map(v->v.substring(11).split(";",2)[0]).findFirst().orElse(null);
        return response;
    }
    private JsonNode ok(String method,String path,String token,Object body) throws Exception {
        var r=request(method,path,token,body);
        assertTrue(r.statusCode()>=200 && r.statusCode()<300,method+" "+path+" returned "+r.statusCode());
        return r.body().isEmpty()?json.nullNode():json.readTree(r.body());
    }
    private long id(String name) {return db.queryForObject("select id from users where username=?",Long.class,name);}
    private String token(String name) {
        return jwt.issue(users.findWithRoleById(id(name)).orElseThrow()).value();
    }
    private void user(String name,String role,String hash) {
        db.update("insert into users(email,username,password_hash,display_name,timezone,role) values (?,?,?,?,?,?)",
            name+"@example.test",name,hash,"Fictional "+name,"UTC",role);
    }
    private void assign(long id,long skill,String type,int level) {
        db.update("insert into user_skills(user_id,skill_id,direction,proficiency) values (?,?,?,?)",id,skill,type,level);
    }
    private void seedBase() {
        password=UUID.randomUUID().toString()+"Aa1!";
        String hash=passwords.encode(password);
        db.update("insert into categories(name,description) values ('Phase Eleven','Fictional benchmark category')");
        long cat=db.queryForObject("select id from categories where name='Phase Eleven'",Long.class);
        for(String s:List.of("Phase Eleven Java","Phase Eleven Python","Phase Eleven Other"))
            db.update("insert into skills(name,category_id,description) values (?,?,?)",s,cat,"Fictional benchmark skill");
        javaId=db.queryForObject("select id from skills where name='Phase Eleven Java'",Long.class);
        pythonId=db.queryForObject("select id from skills where name='Phase Eleven Python'",Long.class);
        user("p11_owner","USER",hash);user("p11_admin","ADMIN",hash);
        ownerId=id("p11_owner");
        assign(ownerId,javaId,"TEACH",4);assign(ownerId,pythonId,"LEARN",1);
        db.update("insert into weekly_availability(user_id,day_of_week,start_time,end_time) values (?,?,?,?)",
            ownerId,"MONDAY","10:00:00","12:00:00");
        owner=token("p11_owner");admin=token("p11_admin");
        seedHash=hash;
    }
    private String seedHash;
    private void candidates(int from,int until) {
        long other=db.queryForObject("select id from skills where name='Phase Eleven Other'",Long.class);
        List<Integer> range=new ArrayList<>();
        for(int i=from;i<until;i++)range.add(i);
        db.batchUpdate("insert into users(email,username,password_hash,display_name,timezone,role) values (?,?,?,?,?,?)",range,500,
            (s,i)->{String name=String.format(Locale.ROOT,"p11_u_%05d",i);
                s.setString(1,name+"@example.test");s.setString(2,name);s.setString(3,seedHash);
                s.setString(4,"Fictional "+name);s.setString(5,"UTC");s.setString(6,"USER");});
        Map<String,Long> ids=new HashMap<>();
        db.query("select id,username from users where username like 'p11_u_%'",rs->{ids.put(rs.getString(2),rs.getLong(1));});
        db.batchUpdate("insert into user_skills(user_id,skill_id,direction,proficiency) values (?,?,?,?)",range,500,
            (s,i)->{s.setLong(1,ids.get(String.format(Locale.ROOT,"p11_u_%05d",i)));s.setLong(2,i%3==0?other:pythonId);
                s.setString(3,"TEACH");s.setInt(4,4);});
        db.batchUpdate("insert into user_skills(user_id,skill_id,direction,proficiency) values (?,?,?,?)",range,500,
            (s,i)->{s.setLong(1,ids.get(String.format(Locale.ROOT,"p11_u_%05d",i)));s.setLong(2,i%2==0?javaId:other);
                s.setString(3,"LEARN");s.setInt(4,1);});
        db.batchUpdate("insert into weekly_availability(user_id,day_of_week,start_time,end_time) values (?,?,?,?)",range,500,
            (s,i)->{s.setLong(1,ids.get(String.format(Locale.ROOT,"p11_u_%05d",i)));s.setString(2,"MONDAY");
                s.setString(3,"09:00:00");s.setString(4,"11:00:00");});
    }
    private static Map<String,Object> stats(List<Double> samples,Sql sql) {
        List<Double> sorted=new ArrayList<>(samples);Collections.sort(sorted);
        double mean=sorted.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        var m=new LinkedHashMap<String,Object>();
        m.put("requests",sorted.size());m.put("mean_ms",mean);m.put("p50_ms",sorted.get((int)Math.ceil(sorted.size()*.5)-1));
        m.put("p95_ms",sorted.get((int)Math.ceil(sorted.size()*.95)-1));
        m.put("p99_ms",sorted.get((int)Math.ceil(sorted.size()*.99)-1));
        m.put("requests_per_second",1000/mean);m.put("error_rate",0);m.put("sql_statements",sql.count());
        m.put("sql_total_ms",sql.ms());m.put("sql_mean_ms",sql.count()==0?0:sql.ms()/sql.count());
        return m;
    }
    private void measure(String name,String path,String token,int samples) throws Exception {
        for(int i=0;i<WARMUP;i++)ok("GET",path,token,null);
        Sql before=sql();List<Double> times=new ArrayList<>();JsonNode last=null;
        for(int i=0;i<samples;i++){
            long start=System.nanoTime();last=ok("GET",path,token,null);times.add((System.nanoTime()-start)/1e6);
        }
        results.put(name,stats(times,sql().minus(before)));
        if(name.startsWith("matching_")) {
            byte[] bytes=json.writeValueAsBytes(last);
            fingerprints.put(name,HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
        }
    }
    private void setupInteraction() throws Exception {
        partnerId=id("p11_u_00002");partner=token("p11_u_00002");
        var e=ok("POST","/api/exchanges",owner,Map.of("receiverId",partnerId,"offeredSkillId",javaId,"requestedSkillId",pythonId));
        exchangeId=e.get("id").asLong();ok("PATCH","/api/exchanges/"+exchangeId+"/accept",partner,null);
    }
    private void mutations() throws Exception {
        List<Double> login=new ArrayList<>(),scheduling=new ArrayList<>();
        Sql before=null;
        for(int i=0;i<WARMUP+SAMPLES;i++) {
            if(i==WARMUP)before=sql();
            long t=System.nanoTime();ok("POST","/api/auth/login",null,Map.of("email","p11_owner@example.test","password",password));
            if(i>=WARMUP)login.add((System.nanoTime()-t)/1e6);
        }
        results.put("login",stats(login,sql().minus(before)));
        LocalDate monday=LocalDate.now(ZoneOffset.UTC).with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.MONDAY));
        before=sql();
        for(int i=0;i<WARMUP+SAMPLES;i++) {
            if(i==WARMUP)before=sql();
            var body=new SessionProposalRequest(exchangeId,ownerId,partnerId,javaId,"Fictional benchmark "+i,
                "Practice fundamentals",monday.atTime(10,0),"Z","UTC",30,false);
            long t=System.nanoTime();ok("POST","/api/sessions",owner,body);
            if(i>=WARMUP)scheduling.add((System.nanoTime()-t)/1e6);
        }
        results.put("session_proposal",stats(scheduling,sql().minus(before)));
    }
    private record Route(String path,boolean admin) {}
    private void plans() {
        var plans=new LinkedHashMap<String,Object>();
        plans.put("candidate_selection",db.queryForList("""
            explain analyze select distinct us.user_id from user_skills us
            join users u on u.id=us.user_id join skills s on s.id=us.skill_id
            join categories c on c.id=s.category_id
            where us.user_id>? and u.active=true and u.id<>? and s.active=true and c.active=true
              and u.preferred_learning_mode in ('ONLINE','IN_PERSON','BOTH')
              and ((us.direction='TEACH' and us.skill_id=?) or (us.direction='LEARN' and us.skill_id=?))
            order by us.user_id limit 512
            """,String.class,0L,ownerId,pythonId,javaId));
        plans.put("notification_unread",db.queryForList("""
            explain analyze select count(*) from notifications
            where user_id=? and read_at is null and dismissed_at is null
            """,String.class,ownerId));
        plans.put("review_summary",db.queryForList("""
            explain analyze select count(*),avg(r.rating) from reviews r
            join learning_sessions s on s.id=r.session_id
            where r.recipient_id=? and r.moderation_status='PUBLISHED' and s.status='COMPLETED'
              and s.teacher_completed_at is not null and s.learner_completed_at is not null
            """,String.class,ownerId));
        plans.put("dashboard_status",db.queryForList("""
            explain analyze select status,count(*) from exchange_requests
            where created_at>=utc_timestamp()-interval 30 day group by status
            """,String.class));
        results.put("representative_explain_analyze",plans);
    }
    private void load() throws Exception {
        List<Route> routes=List.of(new Route("/api/users/search?size=20",false),new Route("/api/matches?size=20",false),
            new Route("/api/exchanges?size=20",false),new Route("/api/sessions?size=20",false),
            new Route("/api/notifications?size=20",false),new Route("/api/admin/dashboard",true));
        var os=(com.sun.management.OperatingSystemMXBean)ManagementFactory.getOperatingSystemMXBean();
        var pool=source.unwrap(HikariDataSource.class);
        List<Object> runs=new ArrayList<>();
        for(int concurrency:new int[]{1,5,10,25}) {
            AtomicLong maxConnections=new AtomicLong(),maxHeap=new AtomicLong();
            var monitor=Executors.newSingleThreadScheduledExecutor();
            monitor.scheduleAtFixedRate(()->{
                maxConnections.accumulateAndGet(pool.getHikariPoolMXBean().getActiveConnections(),Math::max);
                maxHeap.accumulateAndGet(ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(),Math::max);
            },0,20,TimeUnit.MILLISECONDS);
            var workers=Executors.newFixedThreadPool(concurrency);
            Sql before=sql();long cpu=os.getProcessCpuTime(),start=System.nanoTime();
            List<Future<List<Double>>> futures=new ArrayList<>();
            try {
                for(int n=0;n<concurrency;n++)futures.add(workers.submit(()->{
                    List<Double> t=new ArrayList<>();
                    for(Route r:routes) {
                        long s=System.nanoTime();ok("GET",r.path(),r.admin()?admin:owner,null);t.add((System.nanoTime()-s)/1e6);
                    }
                    return t;
                }));
                List<Double> times=new ArrayList<>();
                for(var f:futures)times.addAll(f.get(90,TimeUnit.SECONDS));
                double elapsed=(System.nanoTime()-start)/1e9;
                var row=stats(times,sql().minus(before));
                row.put("concurrency",concurrency);row.put("wall_seconds",elapsed);
                row.put("requests_per_second",times.size()/elapsed);row.put("process_cpu_percent_of_one_core",(os.getProcessCpuTime()-cpu)/1e9/elapsed*100);
                row.put("peak_heap_bytes",maxHeap.get());row.put("peak_active_connections",maxConnections.get());runs.add(row);
                if(maxHeap.get()>Runtime.getRuntime().maxMemory()*.85)break;
            } finally {workers.shutdownNow();monitor.shutdownNow();}
        }
        results.put("mixed_load_at_1000_candidates",runs);
    }
    @Test void runIsolatedMeasurements() throws Exception {
        assertEquals("1",System.getenv("SKILLSWAP_PHASE11_ISOLATED"));
        String label=System.getenv("SKILLSWAP_PHASE11_LABEL");assertTrue(Set.of("baseline","optimized","repeat").contains(label));
        try(var c=source.getConnection()) {
            assertTrue(c.getMetaData().getURL().startsWith("jdbc:mysql://127.0.0.1:"));
            assertEquals("skillswap",c.getCatalog());
        }
        assertEquals(0,db.queryForObject("select count(*) from users",Long.class));
        results.put("label",label);results.put("java",System.getProperty("java.version"));
        results.put("processors",Runtime.getRuntime().availableProcessors());results.put("max_heap_bytes",Runtime.getRuntime().maxMemory());
        results.put("database",db.queryForObject("select version()",String.class));
        results.put("context_start_to_test_ms",System.currentTimeMillis()-context.getStartupDate());
        results.put("warmup",WARMUP);results.put("samples",SAMPLES);
        http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        ok("GET","/api/auth/csrf",null,null);seedBase();
        int previous=0;
        for(int size:new int[]{100,1000,5000,10000}) {
            candidates(previous,size);previous=size;
            measure("matching_"+size,"/api/matches?size=20",owner,SAMPLES);
            if(size==1000 && !label.equals("repeat")) {
                setupInteraction();
                for(var r:List.of(new Route("/api/users/search?size=20",false),new Route("/api/exchanges?size=20",false),
                    new Route("/api/sessions?size=20",false),new Route("/api/notifications?size=20",false),
                    new Route("/api/admin/dashboard",true)))
                    measure(r.path(),r.path(),r.admin()?admin:owner,SAMPLES);
                mutations();load();
            }
        }
        plans();results.put("fingerprints",fingerprints);
        Path out=Path.of(System.getProperty("user.dir")).getParent().resolve(
            label.equals("repeat")?"reports/phase13-evidence":"reports/benchmarks/phase11");
        Files.createDirectories(out);
        if(label.equals("optimized")) {
            JsonNode baseline=json.readTree(out.resolve("baseline.json").toFile()).get("fingerprints");
            assertEquals(json.valueToTree(fingerprints),baseline,"Ranking or response content changed");
        }
        json.writerWithDefaultPrettyPrinter().writeValue(out.resolve(label+".json").toFile(),results);
    }
}
