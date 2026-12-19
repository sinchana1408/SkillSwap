package com.skillswap;
import java.time.*;
import java.util.concurrent.atomic.AtomicReference;
public class MutableSchedulingClock extends Clock {
    private final AtomicReference<Instant> value=new AtomicReference<>(Instant.now());
    public void set(Instant instant) { value.set(instant); }
    @Override public Instant instant() { return value.get(); }
    @Override public ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(ZoneId zone) {
        var self=this;
        return new Clock() {
            public ZoneId getZone() { return zone; }
            public Clock withZone(ZoneId next) { return self.withZone(next); }
            public Instant instant() { return self.instant(); }
        };
    }
}

