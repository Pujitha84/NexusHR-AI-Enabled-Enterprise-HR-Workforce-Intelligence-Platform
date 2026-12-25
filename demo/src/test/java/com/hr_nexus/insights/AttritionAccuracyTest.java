package com.hr_nexus.insights;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AttritionAccuracyTest {

    @Test
    void isOver80PercentOnTheSampleAndBetterThanGuessing() {
        AttritionAccuracy.Result result = AttritionAccuracy.check();

        assertEquals(500, result.people());
        assertTrue(result.accuracy() > 0.80, "accuracy was " + result.accuracy());
        // Most people stay, so always answering "stays" already scores well
        assertTrue(result.accuracy() > result.baseline(),
                "accuracy " + result.accuracy() + ", baseline " + result.baseline());
    }
}
