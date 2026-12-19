package com.skillswap;

import java.sql.*;

/** Test-only inspection of the isolated browser database after the application stops. */
public class Phase8DatabaseProbe {
    private static long count(Connection c,String sql,String... params) throws SQLException {
        try(var s=c.prepareStatement(sql)) {
            for(int i=0;i<params.length;i++)s.setLong(i+1,Long.parseLong(params[i]));
            try(var r=s.executeQuery()){r.next();return r.getLong(1);}
        }
    }
    private static void expect(long actual,long expected,String label){
        if(actual!=expected)throw new IllegalStateException(label+" expected "+expected+" got "+actual);
    }
    public static void main(String[] args) throws Exception {
        String a=System.getenv("PHASE8_USER_A"),b=System.getenv("PHASE8_USER_B");
        try(var c=DriverManager.getConnection(System.getenv("SPRING_DATASOURCE_URL"),"","")){
            expect(count(c,"select count(*) from learning_sessions where teacher_id=? and learner_id=? and status='COMPLETED'",a,b),1,"completed session");
            expect(count(c,"select count(*) from reviews where author_id=? and moderation_status='WITHDRAWN'",a),1,"withdrawal");
            expect(count(c,"select count(*) from reviews where author_id=? and moderation_status='PUBLISHED'",b),1,"published review");
            expect(count(c,"select count(*) from user_blocks where blocker_id=? and blocked_id=?",a,b),1,"block");
            expect(count(c,"select count(*) from notification_preferences where user_id=? and reviews=false",a),1,"preferences");
            expect(count(c,"select count(*) from safety_reports where reporter_id=?",a),3,"confidential reports");
            expect(count(c,"select count(*) from notifications where user_id=? and type='SESSION_REMINDER_24H'",b),1,"24-hour reminder");
            expect(count(c,"select count(*) from notifications where user_id=? and type='SESSION_REMINDER_1H'",b),1,"one-hour reminder");
            System.out.println("PASS: isolated database records, reports, preferences, block, reviews and reminders.");
        }
    }
}
