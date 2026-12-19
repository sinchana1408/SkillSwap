package db.migration;

import java.sql.*;
import java.time.*;
import java.util.*;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Convert legacy UTC-calendar TIME values to local wall times before using JDBC 4.2 time mapping. */
public class V5__local_availability_times extends BaseJavaMigration {
    private static final Logger log=LoggerFactory.getLogger(V5__local_availability_times.class);
    @Override public Integer getChecksum() { return 5001; }
    @Override public void migrate(Context context) throws Exception {
        String configured=System.getProperty("skillswap.legacy-availability-zone",
            System.getenv("SKILLSWAP_LEGACY_AVAILABILITY_ZONE"));
        if(configured==null || configured.isBlank()) {
            try(Statement statement=context.getConnection().createStatement();
                ResultSet rows=statement.executeQuery("select 1 from weekly_availability limit 1")) {
                if(rows.next()) throw new IllegalStateException("Set SKILLSWAP_LEGACY_AVAILABILITY_ZONE to the JVM timezone that wrote legacy availability before running V5");
            }
        }
        ZoneId legacy=configured==null || configured.isBlank()?ZoneOffset.UTC:ZoneId.of(configured);
        int changed=convert(context.getConnection(),legacy);
        if(changed>0) log.info("Converted {} legacy availability rows using JVM timezone {}",changed,legacy);
    }
    private static class Row {
        final long id;
        LocalTime occupied;
        final LocalTime start,end;
        Row(long id,LocalTime occupied,LocalTime start,LocalTime end) {
            this.id=id; this.occupied=occupied; this.start=start; this.end=end;
        }
    }
    private static LocalTime decode(ResultSet r,int column,Calendar utc,ZoneId legacy) throws SQLException {
        return Instant.ofEpochMilli(r.getTime(column,utc).getTime()).atZone(legacy).toLocalTime().withNano(0);
    }
    private static void write(PreparedStatement update,long id,LocalTime start,LocalTime end) throws SQLException {
        update.setObject(1,start,Types.TIME); update.setObject(2,end,Types.TIME); update.setLong(3,id);
        update.executeUpdate();
    }
    private static void convertDay(List<Row> rows,PreparedStatement update) throws SQLException {
        Map<LocalTime,Row> occupied=new HashMap<>(); Set<LocalTime> targets=new HashSet<>();
        Set<Row> pending=new LinkedHashSet<>(rows);
        for(Row row:rows) {
            if(!row.start.isBefore(row.end) || !targets.add(row.start))
                throw new SQLException("Invalid or duplicate converted availability for id "+row.id);
            occupied.put(row.occupied,row);
        }
        while(!pending.isEmpty()) {
            boolean moved=false;
            for(Iterator<Row> it=pending.iterator();it.hasNext();) {
                Row row=it.next(), blocker=occupied.get(row.start);
                if(blocker!=null && blocker!=row) continue;
                write(update,row.id,row.start,row.end);
                occupied.remove(row.occupied); occupied.put(row.start,row);
                row.occupied=row.start; it.remove(); moved=true;
            }
            if(moved) continue;
            // A cycle needs a temporary free start to satisfy the unique user/day/start key.
            Row row=pending.iterator().next(); LocalTime spare=null;
            for(int second=0;second<86399;second++) {
                LocalTime candidate=LocalTime.ofSecondOfDay(second);
                if(!occupied.containsKey(candidate)) { spare=candidate; break; }
            }
            if(spare==null) throw new SQLException("No temporary availability slot for id "+row.id);
            write(update,row.id,spare,spare.plusSeconds(1));
            occupied.remove(row.occupied); occupied.put(spare,row); row.occupied=spare;
        }
    }
    public static int convert(Connection connection,ZoneId legacy) throws SQLException {
        Calendar utc=Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        long after=0; int count=0;
        try(PreparedStatement read=connection.prepareStatement(
                "select id,day_of_week,start_time,end_time from weekly_availability where user_id=? order by id");
            PreparedStatement update=connection.prepareStatement(
                "update weekly_availability set start_time=?,end_time=? where id=?")) {
            while(true) {
                List<Long> users=new ArrayList<>();
                try(PreparedStatement p=connection.prepareStatement(
                        "select distinct user_id from weekly_availability where user_id>? order by user_id limit 500")) {
                    p.setLong(1,after);
                    try(ResultSet r=p.executeQuery()) { while(r.next()) users.add(r.getLong(1)); }
                }
                if(users.isEmpty()) break;
                for(long user:users) {
                    Map<String,List<Row>> days=new LinkedHashMap<>(); read.setLong(1,user);
                    try(ResultSet r=read.executeQuery()) {
                        while(r.next()) {
                            long id=r.getLong(1);
                            LocalTime raw=Instant.ofEpochMilli(r.getTime(3,utc).getTime()).atZone(ZoneOffset.UTC).toLocalTime().withNano(0);
                            Row row=new Row(id,raw,decode(r,3,utc,legacy),decode(r,4,utc,legacy));
                            days.computeIfAbsent(r.getString(2),k->new ArrayList<>()).add(row); count++;
                        }
                    }
                    for(var rows:days.values()) convertDay(rows,update);
                    after=user;
                }
            }
        }
        return count;
    }
}

