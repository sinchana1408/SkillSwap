package com.skillswap.matching;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix="app.matching.weights")
public record MatchWeights(BigDecimal forward, BigDecimal reverse, BigDecimal availability,
                           BigDecimal proficiency, BigDecimal quality) {
    public MatchWeights {
        if(forward==null || reverse==null || availability==null || proficiency==null || quality==null)
            throw new IllegalArgumentException("All matching weights are required");
        var values=List.of(forward,reverse,availability,proficiency,quality);
        if(values.stream().anyMatch(v->v.signum()<0) ||
            values.stream().reduce(BigDecimal.ZERO,BigDecimal::add).compareTo(BigDecimal.ONE)!=0)
            throw new IllegalArgumentException("Matching weights must be nonnegative and sum to 1");
    }
}
