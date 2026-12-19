package com.skillswap;
import com.skillswap.scheduling.SchedulingAvailability;
import com.skillswap.scheduling.SchedulingAvailability.Window;
import com.skillswap.matching.WeeklyInterval;
import com.skillswap.exception.InvalidRequestException;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SchedulingAvailabilityTest {
    private final SchedulingAvailability times=new SchedulingAvailability();
    private static Instant i(String value) { return Instant.parse(value); }
    @Test void resolvesGapsAndRequiresExplicitOffsetForFolds() {
        assertThrows(InvalidRequestException.class,()->times.resolve(LocalDateTime.parse("2025-03-09T02:30"),"America/New_York",null));
        var fold=LocalDateTime.parse("2025-11-02T01:30");
        assertThrows(InvalidRequestException.class,()->times.resolve(fold,"America/New_York",null));
        assertEquals(i("2025-11-02T05:30:00Z"),times.resolve(fold,"America/New_York","-04:00"));
        assertEquals(i("2025-11-02T06:30:00Z"),times.resolve(fold,"America/New_York","-05:00"));
        assertThrows(InvalidRequestException.class,()->times.resolve(fold,"America/New_York","+01:00"));
        assertThrows(InvalidRequestException.class,()->times.zone("Mars/Olympus"));
    }
    @Test void crossDayPartialOverlapAndAdjacentReservations() {
        var a=List.of(new WeeklyInterval(DayOfWeek.MONDAY,LocalTime.of(0,30),LocalTime.of(1,30)));
        var b=List.of(new WeeklyInterval(DayOfWeek.SUNDAY,LocalTime.of(19,15),LocalTime.of(20,30)));
        Instant start=i("2030-01-06T18:00:00Z"),end=i("2030-01-06T22:00:00Z");
        var shared=times.intersect(times.expand(a,"Asia/Kolkata",start,end),times.expand(b,"UTC",start,end));
        assertEquals(List.of(new Window(i("2030-01-06T19:15:00Z"),i("2030-01-06T20:00:00Z"))),shared);
        var reserved=List.of(new Window(i("2030-01-06T19:30:00Z"),i("2030-01-06T19:45:00Z")));
        var slots=times.slots(shared,reserved,15,15);
        assertEquals(2,slots.size());
        assertEquals(i("2030-01-06T19:15:00Z"),slots.get(0).start());
        assertEquals(i("2030-01-06T19:45:00Z"),slots.get(1).start());
        assertTrue(times.covers(a,"Asia/Kolkata",new Window(i("2030-01-06T19:15:00Z"),i("2030-01-06T20:00:00Z"))));
    }
    @Test void weeklyBoundariesSkipNonexistentLocalTimes() {
        var gap=List.of(new WeeklyInterval(DayOfWeek.SUNDAY,LocalTime.of(2,15),LocalTime.of(3,30)));
        assertTrue(times.expand(gap,"America/New_York",i("2025-03-09T00:00:00Z"),i("2025-03-10T00:00:00Z")).isEmpty());
        var fold=List.of(new WeeklyInterval(DayOfWeek.SUNDAY,LocalTime.of(1,0),LocalTime.of(2,0)));
        var spans=times.expand(fold,"America/New_York",i("2025-11-02T00:00:00Z"),i("2025-11-03T00:00:00Z"));
        assertEquals(Duration.ofHours(2),Duration.between(spans.get(0).start(),spans.get(0).end()));
    }
}

