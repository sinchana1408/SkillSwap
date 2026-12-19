package com.skillswap;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
@TestConfiguration
public class SchedulingClockTestConfig {
    @Bean @Primary MutableSchedulingClock schedulingTestClock() { return new MutableSchedulingClock(); }
}

