package com.skillswap.config;
import com.skillswap.matching.MatchWeights;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.*;
@Configuration
@EnableConfigurationProperties(MatchWeights.class)
public class MatchingConfig {
    @Bean Clock matchingClock() { return Clock.systemUTC(); }
}
