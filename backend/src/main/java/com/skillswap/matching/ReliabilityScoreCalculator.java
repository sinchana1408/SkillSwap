package com.skillswap.matching;
import org.springframework.stereotype.Component;
@Component
public class ReliabilityScoreCalculator {
    public double calculate(Double average,long reviews,long completed) {
        if(reviews<0 || completed<0 || (average!=null && (average<1 || average>5 || !Double.isFinite(average))))
            throw new IllegalArgumentException("Invalid reputation statistics");
        double rating=average==null || reviews==0 ? .5 : (reviews*((average-1)/4)+5*.5)/(reviews+5.0);
        double reliability=(completed+2.0)/(completed+4.0);
        return .7*rating+.3*reliability;
    }
}
