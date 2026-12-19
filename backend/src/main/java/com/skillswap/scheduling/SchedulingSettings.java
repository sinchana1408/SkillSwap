package com.skillswap.scheduling;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
@Component
public class SchedulingSettings {
    public final int minMinutes,maxMinutes,stepMinutes,horizonDays;
    public SchedulingSettings(@Value("${app.scheduling.min-minutes:15}") int min,
        @Value("${app.scheduling.max-minutes:120}") int max,@Value("${app.scheduling.step-minutes:15}") int step,
        @Value("${app.scheduling.horizon-days:30}") int horizon) {
        if(min<1 || max<min || max>1440 || step<1 || step>1440 || horizon<1 || horizon>90)
            throw new IllegalArgumentException("Invalid scheduling configuration");
        minMinutes=min; maxMinutes=max; stepMinutes=step; horizonDays=horizon;
    }
    public void duration(int minutes) {
        if(minutes<minMinutes || minutes>maxMinutes) throw new com.skillswap.exception.InvalidRequestException("Duration is outside the scheduling limits.");
    }
}

