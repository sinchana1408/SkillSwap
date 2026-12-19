package com.skillswap.matching;
import com.skillswap.dto.CommonAvailabilityDTO;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class AvailabilityCompatibilityCalculator {
    public record Result(double score,CommonAvailabilityDTO summary) {}
    private record Span(Instant start,Instant end) {}
    private static final int WEEKS=4, SUMMARY_LIMIT=5;
    public Result calculate(Collection<WeeklyInterval> first,String firstZone,
                            Collection<WeeklyInterval> second,String secondZone,Instant reference) {
        LocalDate monday=reference.atZone(ZoneOffset.UTC).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Instant start=monday.atStartOfDay(ZoneOffset.UTC).toInstant(), end=monday.plusWeeks(WEEKS).atStartOfDay(ZoneOffset.UTC).toInstant();
        if(first.isEmpty() || second.isEmpty()) return unknown(start,end);
        List<Span> a,b;
        try {
            a=expand(first,ZoneId.of(firstZone),start,end);
            b=expand(second,ZoneId.of(secondZone),start,end);
        } catch(DateTimeException | NullPointerException e) { return unknown(start,end); }
        if(a.isEmpty() || b.isEmpty()) return unknown(start,end);
        List<Span> intersection=new ArrayList<>();
        int i=0,j=0;
        while(i<a.size() && j<b.size()) {
            Span x=a.get(i), y=b.get(j);
            Instant s=x.start().isAfter(y.start())?x.start():y.start();
            Instant e=x.end().isBefore(y.end())?x.end():y.end();
            if(s.isBefore(e)) intersection.add(new Span(s,e));
            if(x.end().isBefore(y.end())) i++; else j++;
        }
        long overlap=seconds(intersection), union=seconds(a)+seconds(b)-overlap;
        var shared=intersection.stream().limit(SUMMARY_LIMIT)
            .map(s->new CommonAvailabilityDTO.Interval(s.start(),s.end())).toList();
        return new Result(union==0?0:(double)overlap/union,new CommonAvailabilityDTO(true,start,end,overlap/60,shared));
    }
    private Result unknown(Instant start,Instant end) {
        return new Result(.5,new CommonAvailabilityDTO(false,start,end,0,List.of()));
    }
    private long seconds(List<Span> spans) {
        return spans.stream().mapToLong(s->Duration.between(s.start(),s.end()).getSeconds()).sum();
    }
    private List<Span> expand(Collection<WeeklyInterval> weekly,ZoneId zone,Instant start,Instant end) {
        List<Span> spans=new ArrayList<>();
        LocalDate from=start.atZone(zone).toLocalDate().minusDays(2), until=end.atZone(zone).toLocalDate().plusDays(2);
        for(LocalDate date=from; !date.isAfter(until); date=date.plusDays(1)) {
            for(var slot:weekly) {
                if(slot.day()!=date.getDayOfWeek() || !slot.start().isBefore(slot.end())) continue;
                // atZone shifts gaps forward and selects the earlier offset in an overlap.
                Instant s=date.atTime(slot.start()).atZone(zone).toInstant();
                Instant e=date.atTime(slot.end()).atZone(zone).toInstant();
                if(s.isBefore(start)) s=start;
                if(e.isAfter(end)) e=end;
                if(s.isBefore(e)) spans.add(new Span(s,e));
            }
        }
        spans.sort(Comparator.comparing(Span::start).thenComparing(Span::end));
        List<Span> merged=new ArrayList<>();
        for(var span:spans) {
            if(merged.isEmpty() || merged.get(merged.size()-1).end().isBefore(span.start())) merged.add(span);
            else {
                Span last=merged.get(merged.size()-1);
                if(span.end().isAfter(last.end())) merged.set(merged.size()-1,new Span(last.start(),span.end()));
            }
        }
        return merged;
    }
}
