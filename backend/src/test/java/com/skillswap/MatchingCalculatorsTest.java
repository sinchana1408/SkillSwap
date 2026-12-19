package com.skillswap;
import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.matching.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MatchingCalculatorsTest {
    private final SkillCompatibilityCalculator skills=new SkillCompatibilityCalculator();
    private final ProficiencyCompatibilityCalculator proficiency=new ProficiencyCompatibilityCalculator(skills);
    private final AvailabilityCompatibilityCalculator availability=new AvailabilityCompatibilityCalculator();
    private final ReliabilityScoreCalculator quality=new ReliabilityScoreCalculator();
    private final MatchWeights weights=new MatchWeights(new BigDecimal(".35"),new BigDecimal(".35"),
        new BigDecimal(".10"),new BigDecimal(".10"),new BigDecimal(".10"));
    private final MatchScoreCalculator score=new MatchScoreCalculator(weights);
    private SkillFact fact(long id,SkillType type,Proficiency current,Proficiency desired) {
        return new SkillFact(id,"Skill "+id,1L,type,current,desired);
    }
    private SkillFact teach(long id) { return fact(id,SkillType.TEACH,Proficiency.ADVANCED,null); }
    private SkillFact learn(long id) { return fact(id,SkillType.LEARN,Proficiency.BEGINNER,Proficiency.INTERMEDIATE); }
    @Test void directionalCoverageClassificationAndDuplicates() {
        var me=List.of(teach(1),teach(2),learn(3),learn(4));
        var perfect=skills.calculate(me,List.of(teach(3),teach(4),teach(4),learn(1),learn(2)));
        assertEquals(1,perfect.forward()); assertEquals(1,perfect.reverse());
        assertEquals(MatchType.MUTUAL_MATCH,perfect.type()); assertEquals(4,perfect.relevantCount());
        var partial=skills.calculate(me,List.of(teach(3),learn(1),learn(9)));
        assertEquals(.5,partial.forward()); assertEquals(.5,partial.reverse());
        assertEquals(MatchType.MUTUAL_MATCH,partial.type());
        assertEquals(MatchType.ONE_WAY_MATCH,skills.calculate(me,List.of(teach(3))).type());
        assertEquals(MatchType.NO_MATCH,skills.calculate(me,List.of(teach(8),learn(9))).type());
        assertEquals(0,skills.calculate(List.of(),List.of()).forward());
        assertEquals(0,skills.calculate(List.of(),List.of()).reverse());
        assertEquals(perfect,skills.calculate(me,List.of(learn(2),teach(4),learn(1),teach(3))));
    }
    @Test void proficiencyRewardsActualProgressOnly() {
        assertEquals(1,proficiency.pair(Proficiency.ADVANCED,Proficiency.BEGINNER,Proficiency.INTERMEDIATE));
        assertEquals(.5,proficiency.pair(Proficiency.INTERMEDIATE,Proficiency.BEGINNER,Proficiency.ADVANCED));
        assertEquals(0,proficiency.pair(Proficiency.BEGINNER,Proficiency.INTERMEDIATE,Proficiency.EXPERT));
        assertEquals(0,proficiency.calculate(List.of(learn(1)),List.of(teach(2))));
        assertEquals(.5,proficiency.calculate(List.of(learn(1)),List.of(teach(1))));
        assertEquals(1,proficiency.calculate(List.of(learn(1),teach(2)),List.of(teach(1),learn(2))));
        assertEquals(1,proficiency.pair(Proficiency.EXPERT,Proficiency.EXPERT,null));
    }
    private WeeklyInterval slot(DayOfWeek day,int start,int end) {
        return new WeeklyInterval(day,LocalTime.of(start,0),LocalTime.of(end,0));
    }
    private final Instant reference=Instant.parse("2026-02-25T12:00:00Z");
    @Test void overlapUsesUnionAndHandlesMultipleIntervals() {
        var a=List.of(slot(DayOfWeek.MONDAY,9,11),slot(DayOfWeek.WEDNESDAY,9,10));
        var b=List.of(slot(DayOfWeek.MONDAY,10,12),slot(DayOfWeek.WEDNESDAY,9,10));
        var result=availability.calculate(a,"UTC",b,"UTC",reference);
        assertTrue(result.summary().known()); assertEquals(2.0/4,result.score(),1e-9);
        assertEquals(480,result.summary().overlapMinutes()); assertEquals(5,result.summary().intervals().size());
        assertEquals(0,availability.calculate(List.of(slot(DayOfWeek.MONDAY,9,10)),"UTC",
            List.of(slot(DayOfWeek.FRIDAY,9,10)),"UTC",reference).score());
        var missing=availability.calculate(a,"UTC",List.of(),"UTC",reference);
        assertEquals(.5,missing.score()); assertFalse(missing.summary().known());
        assertFalse(availability.calculate(a,"Invalid/Zone",b,"UTC",reference).summary().known());
    }
    @Test void timezoneCrossDayAndDaylightSavingAreEvaluatedByDate() {
        var india=List.of(new WeeklyInterval(DayOfWeek.MONDAY,LocalTime.of(0,30),LocalTime.of(1,30)));
        var utc=List.of(slot(DayOfWeek.SUNDAY,19,20));
        assertEquals(1,availability.calculate(india,"Asia/Kolkata",utc,"UTC",reference).score(),1e-9);
        var ny=List.of(slot(DayOfWeek.SUNDAY,9,10));
        var london=List.of(slot(DayOfWeek.SUNDAY,14,15));
        var dst=availability.calculate(ny,"America/New_York",london,"UTC",reference);
        assertEquals(1.0/7,dst.score(),1e-9); assertEquals(60,dst.summary().overlapMinutes());
        assertEquals(Instant.parse("2026-03-01T14:00:00Z"),dst.summary().intervals().get(0).start());
    }
    @Test void qualityWeightsBoundsAndLabels() {
        assertEquals(.5,quality.calculate(null,0,0),1e-9);
        assertTrue(quality.calculate(5.0,10,20)>quality.calculate(2.0,10,0));
        assertThrows(IllegalArgumentException.class,()->quality.calculate(6.0,1,0));
        assertEquals(new BigDecimal("100.00"),score.calculate(score.breakdown(1,1,1,1,1)));
        assertEquals(new BigDecimal("0.00"),score.calculate(score.breakdown(0,0,0,0,0)));
        assertEquals(new BigDecimal("88.33"),score.calculate(score.breakdown(1,1,1.0/3,1,.5)));
        assertThrows(IllegalArgumentException.class,()->score.calculate(score.breakdown(Double.NaN,0,0,0,0)));
        assertThrows(IllegalArgumentException.class,()->score.calculate(score.breakdown(1.01,0,0,0,0)));
        assertThrows(IllegalArgumentException.class,()->new MatchWeights(BigDecimal.ONE,BigDecimal.ONE,
            BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,()->new MatchWeights(new BigDecimal("-1"),new BigDecimal("2"),
            BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO));
        assertEquals("Excellent compatibility",score.label(new BigDecimal("90")));
        assertEquals("Strong compatibility",score.label(new BigDecimal("75")));
        assertEquals("Good compatibility",score.label(new BigDecimal("60")));
        assertEquals("Limited compatibility",score.label(new BigDecimal("59.99")));
    }
}
