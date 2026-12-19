package com.skillswap;

import com.skillswap.util.CoordinationText;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CoordinationTextTest {
    @Test void rejectsCommonContactAndLocationPatterns() {
        for(String text:new String[]{"Write to learner@example.test","Call +1 202 555 0147",
            "https://meet.google.com/example","zoom.us/j/example","Meet at the library",
            "123 Main Street","Meeting location: Central Park"}) {
            assertTrue(CoordinationText.containsContactOrLocation(text),text);
            assertNull(CoordinationText.safeForDisplay(text));
        }
    }
    @Test void permitsOrdinaryLearningText() {
        for(String text:new String[]{"Practice java.io streams","Meet at least twice",
            "Study SQL joins and Java collections"}) {
            assertFalse(CoordinationText.containsContactOrLocation(text),text);
            assertEquals(text,CoordinationText.safeForDisplay(text));
        }
        assertNull(CoordinationText.safeForDisplay(null));
    }
}
