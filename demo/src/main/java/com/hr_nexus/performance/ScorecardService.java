package com.hr_nexus.performance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Performance scorecard: ratings trend, goal completion and 360 feedback. */
@Service
public class ScorecardService {

    public record RatingPoint(String period, int rating) {
    }

    public record Scorecard(
            Long employeeId,
            String employeeName,
            Double averageRating,
            Double latestRating,
            String trend,
            List<RatingPoint> history,
            int goalsTotal,
            int goalsCompleted,
            double goalCompletionPercent,
            double goalAverageProgress,
            Double feedbackAverage,
            int feedbackCount) {
    }

    private final PerformanceRepository performanceRepository;
    private final GoalRepository goalRepository;
    private final Feedback360Repository feedbackRepository;
    private final EmployeeRepository employeeRepository;

    public ScorecardService(
            PerformanceRepository performanceRepository,
            GoalRepository goalRepository,
            Feedback360Repository feedbackRepository,
            EmployeeRepository employeeRepository) {
        this.performanceRepository = performanceRepository;
        this.goalRepository = goalRepository;
        this.feedbackRepository = feedbackRepository;
        this.employeeRepository = employeeRepository;
    }

    public Scorecard forEmployee(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Employee not found"));

        // Newest first from the repository; the trend needs oldest first
        List<Performance> reviews = new ArrayList<>(
                performanceRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId));
        Collections.reverse(reviews);

        List<RatingPoint> history = new ArrayList<>();
        List<Integer> ratings = new ArrayList<>();
        for (Performance review : reviews) {
            history.add(new RatingPoint(review.getReviewPeriod(), review.getRating()));
            ratings.add(review.getRating());
        }

        Double average = ratings.isEmpty() ? null : round1(mean(ratings));
        Double latest = ratings.isEmpty()
                ? null : (double) ratings.get(ratings.size() - 1);

        List<Goal> goals = goalRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId);
        int completed = 0;
        double progressTotal = 0;
        for (Goal goal : goals) {
            progressTotal += goal.getProgress();
            if (goal.getProgress() >= 100) {
                completed++;
            }
        }
        double completionPercent = goals.isEmpty()
                ? 0 : round1(completed * 100.0 / goals.size());
        double averageProgress = goals.isEmpty()
                ? 0 : round1(progressTotal / goals.size());

        List<Feedback360> feedback = feedbackRepository
                .findBySubjectEmployeeIdOrderByCreatedAtDesc(employeeId);
        Double feedbackAverage = null;
        if (!feedback.isEmpty()) {
            double total = 0;
            for (Feedback360 entry : feedback) {
                total += entry.getRating();
            }
            feedbackAverage = round1(total / feedback.size());
        }

        return new Scorecard(
                employee.getId(),
                employee.getFirstName() + " " + employee.getLastName(),
                average, latest, trendOf(ratings), history,
                goals.size(), completed, completionPercent, averageProgress,
                feedbackAverage, feedback.size());
    }

    /**
     * Trend from ratings listed oldest first: the latest rating compared with
     * the average of the earlier ones (0.5 or more is a real change).
     */
    public static String trendOf(List<Integer> ratingsOldestFirst) {
        if (ratingsOldestFirst == null || ratingsOldestFirst.size() < 2) {
            return "NO_DATA";
        }
        int last = ratingsOldestFirst.get(ratingsOldestFirst.size() - 1);
        double earlier = mean(ratingsOldestFirst.subList(0, ratingsOldestFirst.size() - 1));
        double delta = last - earlier;
        if (delta >= 0.5) {
            return "IMPROVING";
        }
        if (delta <= -0.5) {
            return "DECLINING";
        }
        return "STABLE";
    }

    private static double mean(List<Integer> values) {
        double total = 0;
        for (int value : values) {
            total += value;
        }
        return total / values.size();
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
