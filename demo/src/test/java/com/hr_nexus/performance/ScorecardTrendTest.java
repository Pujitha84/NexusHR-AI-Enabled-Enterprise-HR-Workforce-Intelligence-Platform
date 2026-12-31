package com.hr_nexus.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class ScorecardTrendTest {

    @Test
    void needsTwoRatings() {
        assertEquals("NO_DATA", ScorecardService.trendOf(List.of(4)));
    }

    @Test
    void detectsImprovement() {
        assertEquals("IMPROVING", ScorecardService.trendOf(List.of(3, 3, 4)));
    }

    @Test
    void detectsDecline() {
        assertEquals("DECLINING", ScorecardService.trendOf(List.of(4, 4, 3)));
    }

    @Test
    void smallChangeIsStable() {
        assertEquals("STABLE", ScorecardService.trendOf(List.of(4, 4, 4)));
    }
}
