package com.skillswap.service;
import com.skillswap.dto.PageResponse;
import com.skillswap.dto.AdminDtos.*;
import com.skillswap.exception.InvalidRequestException;
import jakarta.persistence.EntityNotFoundException;
import java.sql.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @PreAuthorize("hasRole('ADMIN')") @Transactional(readOnly=true)
public class AdminQueryService {
    private final NamedParameterJdbcTemplate db; private final Clock clock;
    public AdminQueryService(NamedParameterJdbcTemplate db,Clock clock){this.db=db;this.clock=clock;}
    public Window window(String preset,LocalDate from,LocalDate until){
        LocalDate today=LocalDate.now(clock.withZone(ZoneOffset.UTC));
        if(from!=null || until!=null){
            if(from==null || until==null || !until.isAfter(from) || from.plusDays(366).isBefore(until))
                throw new InvalidRequestException("Provide an exclusive end date and a range of at most 366 days.");
            return new Window(from,until);
        }
        int days=switch(preset==null?"30":preset){case "7"->7;case "30"->30;case "90"->90;
            default->throw new InvalidRequestException("Choose 7, 30 or 90 days.");};
        return new Window(today.minusDays(days-1),today.plusDays(1));
    }
    private MapSqlParameterSource params(Window w){
        return new MapSqlParameterSource().addValue("from",w.start()).addValue("until",w.end());
    }
    private long count(String sql,MapSqlParameterSource p){Long n=db.queryForObject(sql,p,Long.class);return n==null?0:n;}
    private static final String RANGE=" created_at>=:from and created_at<:until ";
    public Dashboard dashboard(Window w){
        var m=new LinkedHashMap<String,Long>();
        for(String key:List.of("registeredUsers","activeAccounts","suspendedAccounts","newRegistrations","categories",
            "activeSkills","teachingSkills","learningSkills","exchangesPENDING","exchangesACCEPTED",
            "exchangesCOMPLETED","exchangesCANCELLED","sessionsPROPOSED","sessionsCONFIRMED","sessionsCOMPLETED",
            "publishedReviews","pendingReports","resolvedReports"))m.put(key,0L);
        // One round trip. Status groups share a scan and the date predicates remain indexable.
        String sql="""
            select 'registeredUsers' as metric,count(*) as amount from users
            union all select 'activeAccounts',count(*) from users where active=true
            union all select 'suspendedAccounts',count(*) from users where active=false
            union all select 'newRegistrations',count(*) from users where %s
            union all select 'categories',count(*) from categories
            union all select 'activeSkills',count(*) from skills s join categories c on c.id=s.category_id where s.active=true and c.active=true
            union all select 'teachingSkills',count(*) from user_skills where direction='TEACH'
            union all select 'learningSkills',count(*) from user_skills where direction='LEARN'
            union all select concat('exchanges',status),count(*) from exchange_requests where %s
                and status in ('PENDING','ACCEPTED','COMPLETED','CANCELLED') group by status
            union all select concat('sessions',status),count(*) from learning_sessions where %s
                and status in ('PROPOSED','CONFIRMED','COMPLETED') group by status
            union all select 'publishedReviews',count(*) from reviews where %s and moderation_status='PUBLISHED'
            union all select 'pendingReports',count(*) from safety_reports where status in ('OPEN','UNDER_REVIEW')
            union all select 'resolvedReports',count(*) from safety_reports where %s and status='RESOLVED'
            """.formatted(RANGE,RANGE,RANGE,RANGE,RANGE);
        db.query(sql,params(w),rs->{String key=rs.getString(1);if(m.containsKey(key))m.put(key,rs.getLong(2));});
        return new Dashboard(w.from().toString(),w.until().toString(),m);
    }
    private List<Bucket> buckets(String sql,MapSqlParameterSource p){
        return db.query(sql,p,(rs,i)->new Bucket(rs.getString(1),rs.getLong(2)));
    }
    private List<Bucket> trend(String table,String time,String condition,Window w){
        return buckets("select cast("+time+" as date),count(*) from "+table+" where "+time+">=:from and "+time+"<:until "+
            condition+" group by cast("+time+" as date) order by cast("+time+" as date)",params(w));
    }
    private List<Bucket> distribution(String table,String column,String time,Window w){
        return buckets("select "+column+",count(*) from "+table+" where "+time+">=:from and "+time+"<:until group by "+column+" order by "+column,params(w));
    }
    public Analytics analytics(String type,Window w){
        var series=new LinkedHashMap<String,List<Bucket>>();
        switch(type){
            case "registrations" -> series.put("registrations",trend("users","created_at","",w));
            case "exchanges" -> {
                series.put("activity",trend("exchange_requests","created_at","",w));
                series.put("statuses",distribution("exchange_requests","status","created_at",w));
            }
            case "sessions" -> {
                series.put("completions",trend("learning_sessions","completed_at","and status='COMPLETED'",w));
                series.put("statuses",distribution("learning_sessions","status","created_at",w));
            }
            case "skills" -> {
                for(String dir:List.of("TEACH","LEARN")){
                    var p=params(w).addValue("dir",dir);
                    series.put(dir.toLowerCase(Locale.ROOT),buckets("select s.name,count(*) from user_skills us join skills s on s.id=us.skill_id "+
                        "where us.direction=:dir and us.created_at>=:from and us.created_at<:until group by s.id,s.name order by count(*) desc,s.name asc limit 10",p));
                }
            }
            case "reviews" -> {
                series.put("ratings",buckets("select rating,count(*) from reviews where moderation_status='PUBLISHED' and "+RANGE+" group by rating order by rating",params(w)));
                series.put("reports",distribution("safety_reports","status","created_at",w));
            }
            default -> throw new EntityNotFoundException();
        }
        return new Analytics(w.from().toString(),w.until().toString(),series);
    }
    private record Spec(String select,String from,String date,Map<String,String> sorts,String search) {}
    private static Map<String,String> sorts(String... pairs){
        var m=new HashMap<String,String>();for(int i=0;i<pairs.length;i+=2)m.put(pairs[i],pairs[i+1]);return Map.copyOf(m);
    }
    private static Spec spec(String resource){
        return switch(resource){
            case "users" -> new Spec("u.id,u.username,u.display_name,u.active,u.role,u.created_at","users u","u.created_at",
                sorts("id","u.id","createdAt","u.created_at","username","u.username","displayName","u.display_name"),
                "(lower(u.username) like :q escape '!' or lower(u.display_name) like :q escape '!')");
            case "categories" -> new Spec("c.id,c.name,c.description,c.active,c.created_at,(select count(*) from skills x where x.category_id=c.id) as skill_count",
                "categories c","c.created_at",sorts("id","c.id","createdAt","c.created_at","name","c.name"),"lower(c.name) like :q escape '!'");
            case "skills" -> new Spec("s.id,s.name,s.description,s.active,s.category_id,c.name as category_name,s.created_at,(select count(*) from user_skills x where x.skill_id=s.id) as usage_count",
                "skills s join categories c on c.id=s.category_id","s.created_at",sorts("id","s.id","createdAt","s.created_at","name","s.name"),"lower(s.name) like :q escape '!'");
            case "exchanges" -> new Spec("e.id,e.sender_id,e.receiver_id,e.offered_skill_id,e.requested_skill_id,e.offered_skill_name,e.requested_skill_name,e.status,e.created_at,e.completed_at,(select count(*) from learning_sessions x where x.exchange_id=e.id) as session_count",
                "exchange_requests e","e.created_at",sorts("id","e.id","createdAt","e.created_at","status","e.status"),null);
            case "sessions" -> new Spec("s.id,s.exchange_id,s.skill_id,s.skill_name,s.status,s.starts_at,s.duration_minutes,s.completed_at,s.created_at",
                "learning_sessions s","s.starts_at",sorts("id","s.id","createdAt","s.created_at","startsAt","s.starts_at","status","s.status"),null);
            case "reviews" -> new Spec("r.id,r.exchange_id,r.session_id,r.skill_id,r.author_id,r.recipient_id,r.rating,r.moderation_status as status,r.created_at,(select count(*) from safety_reports x where x.target_type='REVIEW' and x.target_id=r.id) as report_count",
                "reviews r","r.created_at",sorts("id","r.id","createdAt","r.created_at","rating","r.rating","status","r.moderation_status"),null);
            case "reports" -> new Spec("r.id,r.target_type,r.target_id,r.reason,r.status,r.assigned_admin_id,r.created_at,r.reviewed_at,r.resolved_at",
                "safety_reports r","r.created_at",sorts("id","r.id","createdAt","r.created_at","status","r.status"),null);
            case "announcements" -> new Spec("a.id,a.title,a.message,a.audience,a.status,a.scheduled_at,a.expires_at,a.published_at,a.created_at",
                "system_announcements a","a.created_at",sorts("id","a.id","createdAt","a.created_at","status","a.status"),null);
            case "audit-logs" -> new Spec("a.id,a.admin_id,a.action_type,a.target_type,a.target_id,a.occurred_at,a.reason,a.change_summary,a.outcome,a.correlation_id",
                "admin_audit_logs a","a.occurred_at",sorts("id","a.id","createdAt","a.occurred_at","action","a.action_type"),null);
            default -> throw new EntityNotFoundException();
        };
    }
    private static String like(String q){return "%"+q.strip().toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_")+"%";}
    private static void choice(String v,String... allowed){
        if(v!=null && !Arrays.asList(allowed).contains(v))throw new InvalidRequestException("Unsupported filter.");
    }
    private static String camel(String s){
        StringBuilder b=new StringBuilder();boolean upper=false;
        for(char c:s.toLowerCase(Locale.ROOT).toCharArray()){
            if(c=='_'){upper=true;continue;}b.append(upper?Character.toUpperCase(c):c);upper=false;
        }return b.toString();
    }
    private Map<String,Object> row(ResultSet rs) throws SQLException {
        var out=new LinkedHashMap<String,Object>();var meta=rs.getMetaData();
        for(int i=1;i<=meta.getColumnCount();i++){
            Object value=rs.getObject(i);
            if(value instanceof Timestamp t)value=t.toLocalDateTime().toString()+"Z";
            else if(value instanceof java.sql.Date d)value=d.toLocalDate().toString();
            out.put(camel(meta.getColumnLabel(i)),value);
        }
        if(out.get("displayName") instanceof String name && com.skillswap.util.CoordinationText.containsContactOrLocation(name))
            out.put("displayName",out.get("username"));
        return out;
    }
    public PageResponse<Map<String,Object>> list(String resource,int page,int size,String sort,String direction,String q,
        String status,String role,Long category,Long skill,LocalDate from,LocalDate until,String targetType,Long targetId,
        String type,String reason){
        if(page<0 || page>1000000 || size<1 || size>100 || q!=null && q.length()>100)
            throw new InvalidRequestException("Invalid pagination or search.");
        if(from!=null && until!=null && !until.isAfter(from))throw new InvalidRequestException("End date must follow start date.");
        Spec s=spec(resource);String order=s.sorts.get(sort==null?"createdAt":sort);
        if(order==null)throw new InvalidRequestException("Unsupported sort.");
        choice(direction,"ASC","DESC");var p=new MapSqlParameterSource();var conditions=new ArrayList<String>();
        if(q!=null && !q.isBlank()){
            if(s.search==null)throw new InvalidRequestException("Search is unavailable for this resource.");
            conditions.add(s.search);p.addValue("q",like(q));
        }
        if(from!=null){conditions.add(s.date+">=:from");p.addValue("from",from.atStartOfDay());}
        if(until!=null){conditions.add(s.date+"<:until");p.addValue("until",until.atStartOfDay());}
        if(status!=null){
            switch(resource){
                case "users","categories","skills" -> {
                    choice(status,"ACTIVE","INACTIVE");String alias=resource.equals("users")?"u":resource.equals("categories")?"c":"s";
                    conditions.add(alias+".active=:active");p.addValue("active",status.equals("ACTIVE"));
                }
                case "exchanges" -> {choice(status,"PENDING","ACCEPTED","REJECTED","CANCELLED","COMPLETED");conditions.add("e.status=:status");p.addValue("status",status);}
                case "sessions" -> {choice(status,"PROPOSED","CONFIRMED","DECLINED","CANCELLED","COMPLETED");conditions.add("s.status=:status");p.addValue("status",status);}
                case "reviews" -> {choice(status,"PUBLISHED","HIDDEN","WITHDRAWN","REPORTED");conditions.add(status.equals("REPORTED")?
                    "exists (select 1 from safety_reports x where x.target_type='REVIEW' and x.target_id=r.id)":"r.moderation_status=:status");if(!status.equals("REPORTED"))p.addValue("status",status);}
                case "reports" -> {choice(status,"OPEN","UNDER_REVIEW","RESOLVED","DISMISSED");conditions.add("r.status=:status");p.addValue("status",status);}
                case "announcements" -> {choice(status,"DRAFT","SCHEDULED","PUBLISHED","ARCHIVED");conditions.add("a.status=:status");p.addValue("status",status);}
                default -> throw new InvalidRequestException("Status filter is unavailable.");
            }
        }
        if(role!=null){if(!resource.equals("users"))throw new InvalidRequestException("Role filter is unavailable.");
            choice(role,"USER","ADMIN");conditions.add("u.role=:role");p.addValue("role",role);}
        if(category!=null){if(!resource.equals("skills"))throw new InvalidRequestException("Category filter is unavailable.");
            conditions.add("s.category_id=:category");p.addValue("category",category);}
        if(skill!=null){
            conditions.add(switch(resource){case "exchanges"->"(e.offered_skill_id=:skill or e.requested_skill_id=:skill)";
                case "sessions"->"s.skill_id=:skill";case "reviews"->"r.skill_id=:skill";
                default -> throw new InvalidRequestException("Skill filter is unavailable.");});p.addValue("skill",skill);
        }
        if(targetType!=null || targetId!=null){
            if(!resource.equals("audit-logs"))throw new InvalidRequestException("Target filter is unavailable.");
            if(targetType!=null){choice(targetType,"USER","CATEGORY","SKILL","REPORT","REVIEW","EXCHANGE","SESSION","ANNOUNCEMENT");conditions.add("a.target_type=:targetType");p.addValue("targetType",targetType);}
            if(targetId!=null){conditions.add("a.target_id=:targetId");p.addValue("targetId",targetId);}
        }
        if(type!=null || reason!=null){
            if(!resource.equals("reports"))throw new InvalidRequestException("Report filter is unavailable.");
            if(type!=null){choice(type,"USER","REVIEW","EXCHANGE");conditions.add("r.target_type=:type");p.addValue("type",type);}
            if(reason!=null){choice(reason,"HARASSMENT","SPAM","PERSONAL_INFORMATION","INAPPROPRIATE_CONTENT","OTHER",
                "USER_CONDUCT","INAPPROPRIATE_REVIEW","INAPPROPRIATE_EXCHANGE","PRIVACY_CONCERN","OTHER_POLICY");
                conditions.add("r.reason=:reason");p.addValue("reason",reason);}
        }
        String where=conditions.isEmpty()?"":" where "+String.join(" and ",conditions);
        long total=count("select count(*) from "+s.from+where,p);
        p.addValue("limit",size).addValue("offset",(long)page*size);
        String sql="select "+s.select+" from "+s.from+where+" order by "+order+" "+("ASC".equals(direction)?"asc":"desc")+", 1 desc limit :limit offset :offset";
        var content=db.query(sql,p,(rs,i)->row(rs));
        return new PageResponse<>(content,page,size,total,(int)Math.ceil((double)total/size));
    }
    public Map<String,Object> account(long id){
        var rows=db.query("select u.id,u.username,u.display_name,u.active,u.role,u.created_at,u.updated_at, "+
            "(select count(*) from user_skills x where x.user_id=u.id) as skill_count, "+
            "(select count(*) from exchange_requests x where x.sender_id=u.id or x.receiver_id=u.id) as exchange_count "+
            "from users u where u.id=:id",new MapSqlParameterSource("id",id),(rs,i)->row(rs));
        if(rows.isEmpty())throw new EntityNotFoundException();
        var result=rows.get(0);
        if(com.skillswap.util.CoordinationText.containsContactOrLocation((String)result.get("displayName")))
            result.put("displayName",result.get("username"));
        return result;
    }
    public Map<String,Object> review(long id){
        var rows=db.query("select id,exchange_id,session_id,skill_id,author_id,recipient_id,rating,moderation_status as status,comment,created_at from reviews where id=:id",
            new MapSqlParameterSource("id",id),(rs,i)->row(rs));
        if(rows.isEmpty())throw new EntityNotFoundException();
        var result=rows.get(0);
        if(result.get("comment") instanceof String text)
            result.put("comment",AdminAuditService.safe(com.skillswap.util.CoordinationText.safeForDisplay(text)));
        return result;
    }
}

