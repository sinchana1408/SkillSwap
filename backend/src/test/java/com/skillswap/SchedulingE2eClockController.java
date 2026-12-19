package com.skillswap;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

// Test classpath only. The isolated browser harness supplies a fresh key and binds to loopback.
@RestController @Profile("scheduling-e2e") @RequestMapping("/api/test-clock")
public class SchedulingE2eClockController {
    private final MutableSchedulingClock clock;
    private final byte[] key;
    public SchedulingE2eClockController(MutableSchedulingClock clock,@Value("${skillswap.test-clock-key}") String key) {
        if(key.length()<32) throw new IllegalArgumentException("An isolated test clock key is required");
        this.clock=clock; this.key=key.getBytes(StandardCharsets.UTF_8);
    }
    public record Time(Instant instant) {}
    @PostMapping public Time set(@RequestHeader("X-Scheduling-Test-Key") String supplied,@RequestBody Time input) {
        if(!MessageDigest.isEqual(key,supplied.getBytes(StandardCharsets.UTF_8))) throw new AccessDeniedException("Forbidden");
        if(input.instant()==null) throw new IllegalArgumentException();
        clock.set(input.instant()); return new Time(clock.instant());
    }
}

