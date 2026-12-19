package com.skillswap.matching;
import io.micrometer.core.instrument.*;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;
@Component
public class MatchMetrics {
    private final Timer selection,scoring,request;
    public MatchMetrics(MeterRegistry registry) {
        selection=registry.timer("skillswap.match.candidate.selection");
        scoring=registry.timer("skillswap.match.scoring");
        request=registry.timer("skillswap.match.request");
    }
    public void selection(long nanos) { selection.record(nanos,TimeUnit.NANOSECONDS); }
    public void scoring(long nanos) { scoring.record(nanos,TimeUnit.NANOSECONDS); }
    public void request(long nanos) { request.record(nanos,TimeUnit.NANOSECONDS); }
}
