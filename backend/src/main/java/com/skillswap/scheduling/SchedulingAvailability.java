package com.skillswap.scheduling;

import com.skillswap.exception.InvalidRequestException;
import com.skillswap.matching.WeeklyInterval;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class SchedulingAvailability {
    public record Window(Instant start,Instant end) {
        public boolean overlaps(Window other) { return start.isBefore(other.end) && end.isAfter(other.start); }
        public boolean contains(Window other) { return !start.isAfter(other.start) && !end.isBefore(other.end); }
    }
    public ZoneId zone(String value) {
        if(value==null || !ZoneId.getAvailableZoneIds().contains(value))
            throw new InvalidRequestException("Choose a valid IANA timezone.");
        return ZoneId.of(value);
    }
    public Instant resolve(LocalDateTime local,String zone,String offset) {
        ZoneId z=zone(zone);
        if(local==null) throw new InvalidRequestException("A local start time is required.");
        List<ZoneOffset> offsets=z.getRules().getValidOffsets(local);
        if(offsets.isEmpty()) throw new InvalidRequestException("This local time falls in a daylight saving gap.");
        ZoneOffset selected;
        try { selected=offset==null || offset.isBlank()?null:ZoneOffset.of(offset); }
        catch(DateTimeException e) { throw new InvalidRequestException("Invalid timezone offset."); }
        if(selected==null && offsets.size()>1) throw new InvalidRequestException("This local time is ambiguous. Select an explicit offset.");
        if(selected==null) selected=offsets.get(0);
        if(!offsets.contains(selected)) throw new InvalidRequestException("Offset does not match the selected timezone and time.");
        return local.toInstant(selected);
    }
    public List<Window> expand(Collection<WeeklyInterval> weekly,String timezone,Instant start,Instant end) {
        ZoneId z=zone(timezone);
        LocalDate first=start.atZone(z).toLocalDate().minusDays(1), last=end.atZone(z).toLocalDate().plusDays(1);
        List<Window> spans=new ArrayList<>();
        for(LocalDate day=first; !day.isAfter(last); day=day.plusDays(1)) {
            for(var slot:weekly) {
                if(slot.day()!=day.getDayOfWeek() || !slot.start().isBefore(slot.end())) continue;
                LocalDateTime a=day.atTime(slot.start()), b=day.atTime(slot.end());
                var ao=z.getRules().getValidOffsets(a); var bo=z.getRules().getValidOffsets(b);
                // Skip nonexistent boundaries; choose the earlier offset for ambiguous boundaries.
                if(ao.isEmpty() || bo.isEmpty()) continue;
                Instant s=a.toInstant(ao.get(0)), e=b.toInstant(bo.get(0));
                if(s.isBefore(start)) s=start;
                if(e.isAfter(end)) e=end;
                if(s.isBefore(e)) spans.add(new Window(s,e));
            }
        }
        spans.sort(Comparator.comparing(Window::start).thenComparing(Window::end));
        List<Window> merged=new ArrayList<>();
        for(var w:spans) {
            if(merged.isEmpty() || merged.get(merged.size()-1).end().isBefore(w.start())) merged.add(w);
            else {
                var prev=merged.get(merged.size()-1);
                if(w.end().isAfter(prev.end())) merged.set(merged.size()-1,new Window(prev.start(),w.end()));
            }
        }
        return merged;
    }
    public boolean covers(Collection<WeeklyInterval> weekly,String zone,Window window) {
        return expand(weekly,zone,window.start(),window.end()).stream().anyMatch(w->w.contains(window));
    }
    public List<Window> intersect(List<Window> a,List<Window> b) {
        List<Window> result=new ArrayList<>(); int i=0,j=0;
        while(i<a.size() && j<b.size()) {
            var x=a.get(i); var y=b.get(j);
            Instant s=x.start().isAfter(y.start())?x.start():y.start(), e=x.end().isBefore(y.end())?x.end():y.end();
            if(s.isBefore(e)) result.add(new Window(s,e));
            if(x.end().isBefore(y.end())) i++; else j++;
        }
        return result;
    }
    public List<Window> slots(List<Window> shared,List<Window> reserved,int duration,int step) {
        List<Window> slots=new ArrayList<>(); long seconds=step*60L;
        for(var w:shared) {
            long epoch=w.start().getEpochSecond();
            long aligned=Math.floorDiv(epoch+seconds-1,seconds)*seconds;
            Instant s=Instant.ofEpochSecond(aligned);
            if(s.isBefore(w.start())) s=s.plusSeconds(seconds);
            while(!s.plusSeconds(duration*60L).isAfter(w.end())) {
                var candidate=new Window(s,s.plusSeconds(duration*60L));
                if(reserved.stream().noneMatch(candidate::overlaps)) slots.add(candidate);
                s=s.plusSeconds(seconds);
            }
        }
        return slots;
    }
}

