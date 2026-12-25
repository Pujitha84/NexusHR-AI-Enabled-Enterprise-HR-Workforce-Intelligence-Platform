package com.hr_nexus.insights;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import com.hr_nexus.employee.Employee;

/**
 * Runs AttritionScorer over a labelled sample and counts how often it is right.
 * Medium or high risk counts as "predicted to leave".
 *
 * The sample is synthetic (see tools/attrition_sample.py), so this shows the
 * rules behave sensibly. It does not prove how well they predict real people.
 */
public final class AttritionAccuracy {

    private static final String SAMPLE = "/attrition/sample.csv";

    /**
     * accuracy: share of all predictions that were right.
     * baseline: accuracy of always answering "stays", for comparison.
     * precision: share of flagged people who left.
     * recall: share of leavers who were flagged.
     */
    public record Result(
            int people, int left, int flagged, int flaggedAndLeft,
            double accuracy, double baseline, double precision, double recall) {
    }

    private AttritionAccuracy() {
    }

    public static Result check() {
        int people = 0;
        int left = 0;
        int flagged = 0;
        int flaggedAndLeft = 0;
        LocalDate today = LocalDate.of(2026, 1, 1);

        for (String line : readSample()) {
            // tenure_days, absences_30d, leave_days_90d, ratings, left
            String[] cell = line.split(",", -1);
            Employee employee = new Employee();
            employee.setStatus("ACTIVE");
            employee.setJoiningDate(today.minusDays(Long.parseLong(cell[0])));
            List<Integer> ratings = cell[3].isBlank() ? List.of()
                    : Arrays.stream(cell[3].split(" ")).map(Integer::valueOf).toList();

            boolean risky = !"LOW".equals(AttritionScorer.score(
                    employee, Long.parseLong(cell[1]), Long.parseLong(cell[2]),
                    ratings, today).riskLevel());
            boolean gone = "1".equals(cell[4]);

            people++;
            left += gone ? 1 : 0;
            flagged += risky ? 1 : 0;
            flaggedAndLeft += risky && gone ? 1 : 0;
        }

        int wrong = (flagged - flaggedAndLeft) + (left - flaggedAndLeft);
        return new Result(people, left, flagged, flaggedAndLeft,
                share(people - wrong, people), share(people - left, people),
                share(flaggedAndLeft, flagged), share(flaggedAndLeft, left));
    }

    private static double share(int part, int whole) {
        return whole == 0 ? 0 : (double) part / whole;
    }

    private static List<String> readSample() {
        try (InputStream in = AttritionAccuracy.class.getResourceAsStream(SAMPLE)) {
            if (in == null) {
                throw new IllegalStateException("Missing " + SAMPLE);
            }
            return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .lines().skip(1).filter(line -> !line.isBlank()).toList();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
