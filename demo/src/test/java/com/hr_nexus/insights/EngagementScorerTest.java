package com.hr_nexus.insights;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class EngagementScorerTest {

    @Test
    void strongSignalsGiveHighEngagement() {
        EngagementScorer.Score s = EngagementScorer.score(
                1L, "A", "Eng", 1.0, 5.0, 100.0, 5.0);

        assertEquals(100, s.score().intValue());
        assertEquals("HIGH", s.level());
        assertEquals(4, s.signalsUsed());
    }

    @Test
    void weakSignalsGiveLowEngagement() {
        EngagementScorer.Score s = EngagementScorer.score(
                2L, "B", "Eng", 0.5, 2.0, 10.0, 2.0);

        assertEquals("LOW", s.level());
    }

    @Test
    void missingSignalsAreLeftOutAndWeightsRescaled() {
        // Only attendance is known: the score equals the attendance percentage
        EngagementScorer.Score s = EngagementScorer.score(
                3L, "C", "Eng", 0.8, null, null, null);

        assertEquals(80, s.score().intValue());
        assertEquals(1, s.signalsUsed());
    }

    @Test
    void noDataGivesUnknown() {
        EngagementScorer.Score s = EngagementScorer.score(
                4L, "D", "Eng", null, null, null, null);

        assertNull(s.score());
        assertEquals("UNKNOWN", s.level());
    }
}
