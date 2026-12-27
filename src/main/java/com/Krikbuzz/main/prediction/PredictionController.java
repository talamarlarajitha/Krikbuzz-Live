package com.Krikbuzz.main.prediction;

import com.Krikbuzz.main.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api")
public class PredictionController {

    private final PredictionService predictionService;
    private final PredictionLeaderboardService leaderboardService;

    public PredictionController(
            PredictionService predictionService,
            PredictionLeaderboardService leaderboardService) {
        this.predictionService = predictionService;
        this.leaderboardService = leaderboardService;
    }

    @PostMapping("/matches/{matchId}/predictions")
    public ResponseEntity<PredictionResponse> submitPrediction(
            @PathVariable Long matchId,
            @RequestBody PredictionRequest request,
            @AuthenticationPrincipal User user) {

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Login required.");
        }

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Prediction request is required.");
        }

        Prediction prediction = predictionService.submitPrediction(
                matchId,
                user,
                request.innings(),
                request.over(),
                request.bucket()
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(toResponse(prediction));
    }

    @GetMapping("/predictions/me")
    @Transactional(readOnly = true)
    public ResponseEntity<List<PredictionResponse>> getMyPredictions(
            @AuthenticationPrincipal User user) {

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Login required.");
        }

        List<PredictionResponse> predictions =
                predictionService.getMyPredictions(user)
                        .stream()
                        .map(this::toResponse)
                        .toList();

        return ResponseEntity.ok(predictions);
    }

    @GetMapping("/matches/{matchId}/leaderboard")
    public ResponseEntity<List<PredictionLeaderboardService.LeaderboardEntry>>
    getLeaderboard(@PathVariable Long matchId) {

        return ResponseEntity.ok(
                leaderboardService.getLeaderboard(matchId)
        );
    }

    private PredictionResponse toResponse(Prediction prediction) {
        return new PredictionResponse(
                prediction.getId(),
                prediction.getMatch().getId(),
                prediction.getInnings(),
                prediction.getOverNumber(),
                prediction.getPredictedBucket(),
                prediction.getActualBucket(),
                prediction.getPoints(),
                prediction.getStatus(),
                prediction.getCreatedAt(),
                prediction.getSettledAt()
        );
    }

    public record PredictionRequest(
            Integer innings,
            Integer over,
            String bucket
    ) {}

    public record PredictionResponse(
            Long id,
            Long matchId,
            Integer innings,
            Integer over,
            String predictedBucket,
            String actualBucket,
            Integer points,
            String status,
            java.time.LocalDateTime createdAt,
            java.time.LocalDateTime settledAt
    ) {}
}