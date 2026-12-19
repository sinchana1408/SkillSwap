package com.skillswap.matching;
import com.skillswap.dto.MatchScoreBreakdownDTO;
import com.skillswap.dto.MatchWeightDTO;
import java.math.*;
import org.springframework.stereotype.Component;
@Component
public class MatchScoreCalculator {
    private final MatchWeights weights;
    public MatchScoreCalculator(MatchWeights weights) { this.weights=weights; }
    public MatchScoreBreakdownDTO breakdown(double f,double r,double a,double p,double q) {
        return new MatchScoreBreakdownDTO(f,r,a,p,q,new MatchWeightDTO(weights.forward(),weights.reverse(),weights.availability(),weights.proficiency(),weights.quality()));
    }
    private static BigDecimal component(double v) {
        if(!Double.isFinite(v) || v<0 || v>1) throw new IllegalArgumentException("Component outside 0..1");
        return BigDecimal.valueOf(v);
    }
    public BigDecimal calculate(MatchScoreBreakdownDTO b) {
        return component(b.forward()).multiply(weights.forward())
            .add(component(b.reverse()).multiply(weights.reverse()))
            .add(component(b.availability()).multiply(weights.availability()))
            .add(component(b.proficiency()).multiply(weights.proficiency()))
            .add(component(b.quality()).multiply(weights.quality())).multiply(BigDecimal.valueOf(100))
            .setScale(2,RoundingMode.HALF_UP);
    }
    public String label(BigDecimal score) {
        if(score.compareTo(BigDecimal.valueOf(90))>=0) return "Excellent compatibility";
        if(score.compareTo(BigDecimal.valueOf(75))>=0) return "Strong compatibility";
        if(score.compareTo(BigDecimal.valueOf(60))>=0) return "Good compatibility";
        return "Limited compatibility";
    }
}

