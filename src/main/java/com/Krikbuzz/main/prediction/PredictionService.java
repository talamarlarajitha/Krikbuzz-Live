package com.Krikbuzz.main.prediction;

import com.Krikbuzz.main.match.match.Ball;
import com.Krikbuzz.main.match.match.BallRepository;
import com.Krikbuzz.main.match.match.Match;
import com.Krikbuzz.main.match.match.MatchRepository;
import com.Krikbuzz.main.user.User;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PredictionService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_SETTLED = "SETTLED";
    public static final String STATUS_VOID = "VOID";

    private static final List<String> BUCKETS = List.of("0-5", "6-10", "11+");
    private static final int MAX_INNINGS = 2;
    private static final int MAX_OVERS = 20;
    private static final int LEGAL_BALLS_PER_OVER = 6;
    private static final int MAX_WICKETS = 10;

    private final PredictionRepository predictionRepository;
    private final BallRepository ballRepository;
    private final MatchRepository matchRepository;

    public PredictionService(
            PredictionRepository predictionRepository,
            BallRepository ballRepository,
            MatchRepository matchRepository) {
        this.predictionRepository = predictionRepository;
        this.ballRepository = ballRepository;
        this.matchRepository = matchRepository;
    }

    @Transactional
    public Prediction submitPrediction(
            Long matchId,
            User user,
            Integer innings,
            Integer overNumber,
            String bucket) {

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Login required.");
        }

        String normalizedBucket = bucket == null ? null : bucket.trim();
        if (normalizedBucket == null || !BUCKETS.contains(normalizedBucket)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid prediction bucket. Allowed values: 0-5, 6-10, 11+.");
        }

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Match not found."));

        if (!"LIVE".equalsIgnoreCase(match.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Match is not live.");
        }

        if (innings == null || innings < 1 || innings > MAX_INNINGS
                || overNumber == null || overNumber < 1 || overNumber > MAX_OVERS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid innings or over. Innings must be 1-2 and over must be 1-20.");
        }

        int currentInnings = match.getInnings() == null ? 1 : match.getInnings();
        int currentLegalBalls = match.getLegalBalls() == null ? 0 : match.getLegalBalls();
        int currentWickets = match.getWickets() == null ? 0 : match.getWickets();

        if (innings < currentInnings) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Predictions are locked because this innings has already ended.");
        }

        if (innings == currentInnings) {
            if (currentWickets >= MAX_WICKETS
                    || currentLegalBalls >= MAX_OVERS * LEGAL_BALLS_PER_OVER) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Predictions are locked because this innings has already ended.");
            }

            int completedOvers = currentLegalBalls / LEGAL_BALLS_PER_OVER;
            if (overNumber <= completedOvers) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Predictions are locked because this over has already started.");
            }
        }

        // Predictions are accepted only before the first delivery of that over (including extras).
        boolean overAlreadyStarted = ballRepository
                .existsByMatch_IdAndInningsAndOverNumber(
                        matchId, innings, overNumber);

        if (overAlreadyStarted) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Predictions are locked because this over has started.");
        }

        boolean alreadyPredicted = predictionRepository
                .existsByMatch_IdAndUser_IdAndInningsAndOverNumber(
                        matchId, user.getId(), innings, overNumber);

        if (alreadyPredicted) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You have already predicted for this over.");
        }

        Prediction prediction = new Prediction();
        prediction.setMatch(match);
        prediction.setUser(user);
        prediction.setInnings(innings);
        prediction.setOverNumber(overNumber);
        prediction.setPredictedBucket(normalizedBucket);
        prediction.setPoints(0);
        prediction.setStatus(STATUS_PENDING);

        try {
            return predictionRepository.save(prediction);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You have already predicted for this over.");
        }
    }

    @Transactional
    public void settleOver(
            Long matchId,
            Integer innings,
            Integer overNumber) {

        if (matchId == null || innings == null || overNumber == null) {
            return;
        }

        List<Ball> overBalls = ballRepository
                .findByMatch_IdAndInningsAndOverNumberOrderBySeqAsc(
                        matchId, innings, overNumber);

        if (overBalls.isEmpty()) {
            return;
        }

        long legalBalls = overBalls.stream()
                .filter(Ball::isLegalBall)
                .count();

        // Settle only after six legal deliveries.
        if (legalBalls < LEGAL_BALLS_PER_OVER) {
            return;
        }

        List<Prediction> predictions =
                predictionRepository.findByMatch_IdAndInningsAndOverNumber(
                        matchId, innings, overNumber);

        settlePredictionsForCompletedOver(predictions, overBalls);
    }

    @Transactional
    public void voidPendingPredictionsForInnings(
            Long matchId,
            Integer innings) {

        if (matchId == null || innings == null) {
            return;
        }

        List<Prediction> pendingPredictions =
                predictionRepository.findByMatch_IdAndInningsAndStatus(
                        matchId, innings, STATUS_PENDING);

        if (pendingPredictions.isEmpty()) {
            return;
        }

        Map<Integer, List<Prediction>> byOver = new LinkedHashMap<>();
        for (Prediction prediction : pendingPredictions) {
            byOver.computeIfAbsent(
                    prediction.getOverNumber(),
                    key -> new ArrayList<>()
            ).add(prediction);
        }

        List<Prediction> toVoid = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (Map.Entry<Integer, List<Prediction>> entry : byOver.entrySet()) {
            Integer overNumber = entry.getKey();
            List<Ball> overBalls = ballRepository
                    .findByMatch_IdAndInningsAndOverNumberOrderBySeqAsc(
                            matchId, innings, overNumber);

            long legalBalls = overBalls.stream()
                    .filter(Ball::isLegalBall)
                    .count();

            // If the final over actually completed 6 legal deliveries, settle it instead of voiding.
            if (legalBalls >= LEGAL_BALLS_PER_OVER) {
                settlePredictionsForCompletedOver(entry.getValue(), overBalls);
                continue;
            }

            for (Prediction prediction : entry.getValue()) {
                if (!STATUS_PENDING.equalsIgnoreCase(prediction.getStatus())) {
                    continue;
                }

                prediction.setActualBucket(null);
                prediction.setPoints(0);
                prediction.setStatus(STATUS_VOID);
                prediction.setSettledAt(now);
                toVoid.add(prediction);
            }
        }

        if (!toVoid.isEmpty()) {
            predictionRepository.saveAll(toVoid);
        }
    }

    private void settlePredictionsForCompletedOver(
            List<Prediction> predictions,
            List<Ball> overBalls) {

        if (predictions.isEmpty()) {
            return;
        }

        int runs = overBalls.stream()
                .mapToInt(ball -> ball.getTotalRuns() == null
                        ? 0 : ball.getTotalRuns())
                .sum();

        String actualBucket = getBucket(runs);
        LocalDateTime now = LocalDateTime.now();
        List<Prediction> toUpdate = new ArrayList<>();

        for (Prediction prediction : predictions) {
            if (!STATUS_PENDING.equalsIgnoreCase(prediction.getStatus())) {
                continue;
            }

            String predicted = prediction.getPredictedBucket();

            int points = calculatePoints(predicted, actualBucket);

            prediction.setActualBucket(actualBucket);
            prediction.setPoints(points);
            prediction.setStatus(STATUS_SETTLED);
            prediction.setSettledAt(now);
            toUpdate.add(prediction);
        }

        if (!toUpdate.isEmpty()) {
            predictionRepository.saveAll(toUpdate);
        }
    }

    private int calculatePoints(String predicted, String actual) {
        if (predicted == null || actual == null) {
            return 0;
        }

        if (predicted.equals(actual)) {
            return 10;
        }

        return areAdjacent(predicted, actual) ? 3 : 0;
    }

    private String getBucket(int runs) {
        if (runs <= 5) return "0-5";
        if (runs <= 10) return "6-10";
        return "11+";
    }

    private boolean areAdjacent(String first, String second) {
        int firstIndex = BUCKETS.indexOf(first);
        int secondIndex = BUCKETS.indexOf(second);

        return firstIndex >= 0
                && secondIndex >= 0
                && Math.abs(firstIndex - secondIndex) == 1;
    }

    @Transactional(readOnly = true)
    public List<Prediction> getMyPredictions(User user) {
        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Login required.");
        }

        return predictionRepository
                .findByUser_IdOrderByCreatedAtDesc(user.getId());
    }
}