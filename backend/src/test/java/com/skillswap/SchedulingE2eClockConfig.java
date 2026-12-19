package com.skillswap;
import org.springframework.context.annotation.*;
@Configuration @Profile("scheduling-e2e")
public class SchedulingE2eClockConfig {
    @Bean @Primary MutableSchedulingClock e2eClock() { return new MutableSchedulingClock(); }
}

