package com.Krikbuzz.main.prediction;

import com.Krikbuzz.main.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class FanDashboardService {

    private final PredictionRepository predictionRepository;

    public FanDashboardService(PredictionRepository predictionRepository) {
        this.predictionRepository = predictionRepository;
    }

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(User user) {

        List<Prediction> myPredictions =
                predictionRepository.findByUser_IdOrderByCreatedAtDesc(
                        user.getId()
                );

        int totalPoints = 0;
        int exact = 0;
        int adjacent = 0;
        int incorrect = 0;
        int settled = 0;

        for (Prediction prediction : myPredictions) {

            if (!PredictionService.STATUS_SETTLED.equalsIgnoreCase(prediction.getStatus())) {
                continue;
            }

            int points = prediction.getPoints() == null ? 0 : prediction.getPoints();
            settled++;
            totalPoints += points;

            if (points == 10) {
                exact++;
            } else if (points == 3) {
                adjacent++;
            } else {
                incorrect++;
            }
        }

        double accuracy = calculateAccuracy(exact, settled);

        // Calculate global rank using settled predictions across all matches.
        List<Prediction> settledPredictions =
                predictionRepository.findByStatus(PredictionService.STATUS_SETTLED);

        Map<Long, RankStats> userStats = new LinkedHashMap<>();

        for (Prediction prediction : settledPredictions) {
            if (!PredictionService.STATUS_SETTLED.equalsIgnoreCase(prediction.getStatus())) {
                continue;
            }

            Long userId = prediction.getUser().getId();
            int points = prediction.getPoints() == null ? 0 : prediction.getPoints();

            RankStats stats = userStats.computeIfAbsent(userId, id -> new RankStats(id));
            stats.totalPoints += points;
            stats.settledPredictions++;
            if (points == 10) {
                stats.exactPredictions++;
            }
        }

        List<RankStats> ranking = userStats.values().stream()
                .sorted(
                        Comparator.comparingInt((RankStats s) -> s.totalPoints)
                                .reversed()
                                .thenComparing(
                                        Comparator.comparingDouble(
                                                (RankStats s) -> calculateAccuracy(
                                                        s.exactPredictions,
                                                        s.settledPredictions
                                                )
                                        ).reversed()
                                )
                                .thenComparingLong(s -> s.userId)
                )
                .toList();

        int rank = 0;

        for (int i = 0; i < ranking.size(); i++) {
            RankStats current = ranking.get(i);
            int currentRank = i + 1;

            if (i > 0) {
                RankStats previous = ranking.get(i - 1);
                double prevAccuracy = calculateAccuracy(
                        previous.exactPredictions, previous.settledPredictions);
                double currAccuracy = calculateAccuracy(
                        current.exactPredictions, current.settledPredictions);

                if (current.totalPoints == previous.totalPoints
                        && Double.compare(currAccuracy, prevAccuracy) == 0) {
                    currentRank = current.displayRank = previous.displayRank;
                } else {
                    current.displayRank = currentRank;
                }
            } else {
                current.displayRank = currentRank;
            }

            if (current.userId.equals(user.getId())) {
                rank = currentRank;
                break;
            }
        }

        // Achievements based on settled predictions.
        List<String> achievements = new ArrayList<>();

        if (exact >= 1) achievements.add("First Exact Prediction");
        if (exact >= 5) achievements.add("Prediction Pro");
        if (exact >= 10) achievements.add("Cricket Expert");
        if (totalPoints >= 50) achievements.add("50 Points Club");
        if (totalPoints >= 100) achievements.add("Century Club");
        if (settled >= 20 && accuracy >= 50) {
            achievements.add("Consistent Predictor");
        }

        return new DashboardResponse(
                user.getId(),
                user.getName(),
                totalPoints,
                myPredictions.size(),
                settled,
                exact,
                adjacent,
                incorrect,
                accuracy,
                rank,
                achievements
        );
    }

    private double calculateAccuracy(int exact, int settled) {
        return settled == 0
                ? 0.0
                : Math.round(exact * 10000.0 / settled) / 100.0;
    }

    private static class RankStats {
        private final Long userId;
        private int totalPoints;
        private int settledPredictions;
        private int exactPredictions;
        private int displayRank;

        private RankStats(Long userId) {
            this.userId = userId;
        }
    }

    public record DashboardResponse(
            Long userId,
            String name,
            int totalPoints,
            int totalPredictions,
            int settledPredictions,
            int exactPredictions,
            int adjacentPredictions,
            int incorrectPredictions,
            double accuracy,
            int rank,
            List<String> achievements
    ) {}
}