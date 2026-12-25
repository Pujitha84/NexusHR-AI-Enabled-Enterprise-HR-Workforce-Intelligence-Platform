package com.hr_nexus.insights;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Engagement score from 0 to 100, built from four signals. Each signal is
 * turned into a 0-100 value and weighted; signals with no data are left out
 * and the remaining weights are scaled up so the score stays fair.
 *
 *   attendance rate (last 30 days) ..... 30%
 *   average performance rating ......... 30%
 *   average goal progress .............. 20%
 *   average 360 feedback rating ........ 20%
 *
 * 75 and above is HIGH, 50 to 74 is MODERATE, below 50 is LOW. With no data
 * at all the level is UNKNOWN.
 */
public final class EngagementScorer {

    private EngagementScorer() {
    }

    public record Score(
            Long employeeId,
            String employeeName,
            String department,
            Integer score,
            String level,
            int signalsUsed,
            List<String> drivers) {
    }

    public static Score score(
            Long employeeId, String name, String department,
            Double attendanceRate,   // 0.0 - 1.0, null when nothing recorded
            Double averageRating,    // 1 - 5
            Double goalProgress,     // 0 - 100
            Double feedbackRating) { // 1 - 5

        double weighted = 0;
        double weights = 0;
        int used = 0;
        List<String> drivers = new ArrayList<>();

        if (attendanceRate != null) {
            double value = clamp(attendanceRate * 100);
            weighted += value * 30;
            weights += 30;
            used++;
            drivers.add(String.format(Locale.ROOT,
                    "Attendance %.0f%% over the last 30 days", value));
        }
        if (averageRating != null) {
            double value = clamp((averageRating - 1) / 4.0 * 100);
            weighted += value * 30;
            weights += 30;
            used++;
            drivers.add(String.format(Locale.ROOT,
                    "Average performance rating %.1f out of 5", averageRating));
        }
        if (goalProgress != null) {
            double value = clamp(goalProgress);
            weighted += value * 20;
            weights += 20;
            used++;
            drivers.add(String.format(Locale.ROOT,
                    "Goals %.0f%% complete on average", value));
        }
        if (feedbackRating != null) {
            double value = clamp((feedbackRating - 1) / 4.0 * 100);
            weighted += value * 20;
            weights += 20;
            used++;
            drivers.add(String.format(Locale.ROOT,
                    "Average 360 feedback %.1f out of 5", feedbackRating));
        }

        if (used == 0) {
            drivers.add("Not enough data yet");
            return new Score(employeeId, name, department, null, "UNKNOWN", 0, drivers);
        }

        int score = (int) Math.round(weighted / weights);
        String level = score >= 75 ? "HIGH" : score >= 50 ? "MODERATE" : "LOW";
        return new Score(employeeId, name, department, score, level, used, drivers);
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(100, value));
    }
}
