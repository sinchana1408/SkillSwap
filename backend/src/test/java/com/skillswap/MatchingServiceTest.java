package com.skillswap;
import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.matching.*;
import com.skillswap.repository.*;
import com.skillswap.service.SkillMatchingService;
import com.skillswap.service.SafetyService;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MatchingServiceTest {
    @Test void emptyProfileDoesNotScanCandidates() {
        var users=mock(UserRepository.class); var skills=mock(UserSkillRepository.class);
        var availability=mock(AvailabilityRepository.class); var reviews=mock(ReviewRepository.class);
        var sessions=mock(LearningSessionRepository.class); var metrics=mock(MatchMetrics.class);
        var compat=new SkillCompatibilityCalculator();
        var service=new SkillMatchingService(users,skills,availability,reviews,sessions,compat,
            new ProficiencyCompatibilityCalculator(compat),new AvailabilityCompatibilityCalculator(),
            new ReliabilityScoreCalculator(),mock(MatchScoreCalculator.class),metrics,Clock.systemUTC(),mock(SafetyService.class));
        when(users.matchUsers(List.of(1L))).thenReturn(List.of(new MatchUser(1L,"example","Example",null,"UTC",LearningMode.BOTH)));
        when(skills.matchSkillsForUsers(List.of(1L))).thenReturn(List.of());
        when(availability.intervalsForUsers(List.of(1L))).thenReturn(List.of());
        assertEquals(0,service.recommend(1,0,20,null,null,null,null,null).totalElements());
        verify(skills,never()).candidateIds(anyLong(),anyLong(),anyCollection(),anyCollection(),any(),any(),anyCollection(),any());
        assertThrows(IllegalArgumentException.class,()->service.recommend(1,-1,20,null,null,null,null,null));
    }
}

