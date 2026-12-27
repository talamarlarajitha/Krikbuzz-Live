package com.Krikbuzz.main.prediction;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PredictionLeaderboardService {

    private final PredictionRepository predictionRepository;

    public PredictionLeaderboardService(
            PredictionRepository predictionRepository) {
        this.predictionRepository = predictionRepository;
    }

    @Transactional(readOnly = true)
    public List<LeaderboardEntry> getLeaderboard(Long matchId) {

        List<Prediction> predictions =
                predictionRepository.findByMatch_IdOrderByCreatedAtDesc(matchId);

        Map<Long, PlayerStats> stats = new LinkedHashMap<>();

        for (Prediction prediction : predictions) {

            Long userId = prediction.getUser().getId();

            PlayerStats player = stats.computeIfAbsent(
                    userId,
                    id -> new PlayerStats(
                            id,
                            prediction.getUser().getName()
                    )
            );

            player.totalPredictions++;

            if (PredictionService.STATUS_SETTLED.equalsIgnoreCase(prediction.getStatus())) {
                int points = prediction.getPoints() == null ? 0 : prediction.getPoints();
                player.settledPredictions++;
                player.totalPoints += points;

                if (points == 10) {
                    player.exactPredictions++;
                }
            }
        }

        return stats.values().stream()
                .map(player -> new LeaderboardEntry(
                        player.userId,
                        player.name,
                        player.totalPoints,
                        player.totalPredictions,
                        player.exactPredictions,
                        player.settledPredictions,
                        player.settledPredictions == 0
                                ? 0.0
                                : Math.round(
                                player.exactPredictions * 10000.0
                                        / player.settledPredictions
                        ) / 100.0
                ))
                .sorted(
                        Comparator.comparingInt(LeaderboardEntry::totalPoints)
                                .reversed()
                                .thenComparing(
                                        Comparator.comparingDouble(
                                                LeaderboardEntry::accuracy
                                        ).reversed()
                                )
                                .thenComparing(
                                        Comparator.comparingInt(
                                                LeaderboardEntry::exactPredictions
                                        ).reversed()
                                )
                                .thenComparing(
                                        LeaderboardEntry::name,
                                        String.CASE_INSENSITIVE_ORDER
                                )
                )
                .toList();
    }

    private static class PlayerStats {
        private final Long userId;
        private final String name;
        private int totalPoints;
        private int totalPredictions;
        private int settledPredictions;
        private int exactPredictions;

        private PlayerStats(Long userId, String name) {
            this.userId = userId;
            this.name = name;
        }
    }

    public record LeaderboardEntry(
            Long userId,
            String name,
            int totalPoints,
            int totalPredictions,
            int exactPredictions,
            int settledPredictions,
            double accuracy
    ) {}
}