package com.skillswap;
import java.sql.*;

/** Checks only the isolated database identified by the browser harness. */
public class Phase10DatabaseProbe {
    private static void check(Connection c,String sql,String... ids)throws SQLException {
        try(var q=c.prepareStatement(sql)){
            for(int i=0;i<ids.length;i++)q.setLong(i+1,Long.parseLong(ids[i]));
            try(var r=q.executeQuery()){r.next();if(r.getLong(1)<1)throw new IllegalStateException("Database assertion failed: "+sql);}
        }
    }
    public static void main(String[] args)throws Exception{
        if(!"1".equals(System.getenv("SKILLSWAP_ISOLATED_E2E")))throw new IllegalStateException("Isolated database required.");
        String url=System.getenv("SPRING_DATASOURCE_URL");
        if(url==null || !url.startsWith("jdbc:mysql://127.0.0.1:"))throw new IllegalStateException("Loopback MySQL required.");
        try(var c=DriverManager.getConnection(url,System.getenv("SPRING_DATASOURCE_USERNAME"),System.getenv("SPRING_DATASOURCE_PASSWORD"))){
            String a=System.getenv("PHASE10_ADMIN_ID"),b=System.getenv("PHASE10_USER_B"),target=System.getenv("PHASE10_USER_C");
            check(c,"select count(*) from users where id=? and role='ADMIN' and active=true",a);
            check(c,"select count(*) from users where id=? and active=true",target);
            check(c,"select count(*) from safety_reports where reporter_id=? and status='RESOLVED'",b);
            check(c,"select count(*) from reviews where recipient_id=? and moderation_status='HIDDEN'",b);
            check(c,"select count(*) from user_skills us join skills s on s.id=us.skill_id where us.user_id=? and s.active=false",b);
            check(c,"select count(*) from notifications where user_id=? and type='SYSTEM_ANNOUNCEMENT'",b);
            for(String action:new String[]{"CATEGORY_CREATED","SKILL_CREATED","SKILL_STATUS","REPORT_RESOLVED","REVIEW_HIDDEN","ACCOUNT_SUSPENDED","ACCOUNT_REACTIVATED","ANNOUNCEMENT_PUBLISHED"})
                check(c,"select count(*) from admin_audit_logs where admin_id=? and action_type='"+action+"'",a);
            check(c,"select count(*) from flyway_schema_history where version='10' and success=true");
        }
        System.out.println("PASS: isolated MySQL administrative records and history.");
    }
}

