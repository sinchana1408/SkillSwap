package com.skillswap.service;
import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.exception.*;
import com.skillswap.repository.*;
import java.util.*;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AvailabilityService {
    private final UserRepository users; private final AvailabilityRepository availability;
    public AvailabilityService(UserRepository users,AvailabilityRepository availability) { this.users=users; this.availability=availability; }
    private User lock(long id) { return users.lockById(id).filter(User::isActive).orElseThrow(AuthException::new); }
    private AvailabilityView view(Availability a,User u) {
        return new AvailabilityView(a.getId(),a.getDayOfWeek(),a.getStartTime(),a.getEndTime(),u.getTimezone());
    }
    @Transactional(readOnly=true) public List<AvailabilityView> mine(long id) {
        User u=users.findById(id).filter(User::isActive).orElseThrow(AuthException::new);
        return availability.findByUserIdOrderByDayOfWeekAscStartTimeAsc(id).stream().map(a->view(a,u)).toList();
    }
    private void validate(long id,Long exclude,AvailabilityRequest r) {
        if(!r.startTime().isBefore(r.endTime())) throw new InvalidRequestException("Start time must precede end time.");
        if(r.startTime().getNano()!=0 || r.endTime().getNano()!=0) throw new InvalidRequestException("Use whole seconds.");
        for(Availability a:availability.findByUserIdOrderByDayOfWeekAscStartTimeAsc(id)) {
            if(!a.getId().equals(exclude) && a.getDayOfWeek()==r.dayOfWeek()
                && r.startTime().isBefore(a.getEndTime()) && r.endTime().isAfter(a.getStartTime()))
                throw new ResourceConflictException("Availability intervals cannot overlap.");
        }
    }
    @Transactional public AvailabilityView add(long id,AvailabilityRequest r) {
        User u=lock(id); validate(id,null,r);
        return view(availability.saveAndFlush(new Availability(u,r.dayOfWeek(),r.startTime(),r.endTime())),u);
    }
    @Transactional public AvailabilityView edit(long id,long interval,AvailabilityRequest r) {
        User u=lock(id); Availability a=availability.findByIdAndUserId(interval,id).orElseThrow(EntityNotFoundException::new);
        validate(id,interval,r); a.update(r.dayOfWeek(),r.startTime(),r.endTime()); return view(a,u);
    }
    @Transactional public void remove(long id,long interval) {
        lock(id); availability.delete(availability.findByIdAndUserId(interval,id).orElseThrow(EntityNotFoundException::new));
    }
}
