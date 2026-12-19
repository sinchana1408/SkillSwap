package com.skillswap.entity;
import jakarta.persistence.*;
import java.time.DayOfWeek;
import java.time.LocalTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.JdbcType;
import org.hibernate.type.descriptor.jdbc.LocalTimeJdbcType;
import org.hibernate.type.SqlTypes;

@Entity @Table(name = "weekly_availability")
public class Availability extends IdentifiedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "day_of_week", length = 10, nullable = false)
    private DayOfWeek dayOfWeek;
    @JdbcType(LocalTimeJdbcType.class) @Column(name = "start_time", nullable = false) private LocalTime startTime;
    @JdbcType(LocalTimeJdbcType.class) @Column(name = "end_time", nullable = false) private LocalTime endTime;
    protected Availability() {}
    public Availability(User user, DayOfWeek day, LocalTime start, LocalTime end) {
        this.user = user; update(day, start, end);
    }
    public void update(DayOfWeek day, LocalTime start, LocalTime end) {
        dayOfWeek = day; startTime = start; endTime = end;
    }
    public DayOfWeek getDayOfWeek() { return dayOfWeek; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
}

