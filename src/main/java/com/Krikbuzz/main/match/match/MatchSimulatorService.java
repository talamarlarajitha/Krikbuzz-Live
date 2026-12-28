package com.Krikbuzz.main.match.match;

import com.Krikbuzz.main.prediction.PredictionService;
import com.Krikbuzz.main.websocket.BallWebSocketPublisher;

import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class MatchSimulatorService {

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final BallWebSocketPublisher ballWebSocketPublisher;
    private final PredictionService predictionService;

    private final Random random = new Random();
    private final AtomicLong activeMatchId = new AtomicLong(0);

    public MatchSimulatorService(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            BallWebSocketPublisher ballWebSocketPublisher,
            PredictionService predictionService) {

        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.ballWebSocketPublisher = ballWebSocketPublisher;
        this.predictionService = predictionService;
    }

    public synchronized void startSimulation(Long matchId) {

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Match not found"));

        if (!"LIVE".equalsIgnoreCase(match.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only LIVE matches can be simulated");
        }

        if (!activeMatchId.compareAndSet(0, matchId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Another simulator is already running");
        }
    }

    public synchronized void stopSimulation(Long matchId) {

        long runningMatchId = activeMatchId.get();

        if (runningMatchId == 0 || runningMatchId != matchId) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The requested match is not being simulated");
        }

        activeMatchId.set(0);
    }

    public Long getActiveMatchId() {
        long id = activeMatchId.get();
        return id == 0 ? null : id;
    }

    // One ball every 70 seconds by default, so a full T20 match lasts about 5 hours
    // (like real cricket). Change with env var BALL_INTERVAL_MS (e.g. 3000 for a fast demo).
    @Scheduled(fixedDelayString = "${ball-interval-ms:${BALL_INTERVAL_MS:70000}}")
    @Transactional
    public void simulateNextBall() {

        Long runningMatchId = getActiveMatchId();

        if (runningMatchId == null) {
            return;
        }

        Match match = matchRepository.findById(runningMatchId)
                .orElse(null);

        if (match == null ||
                !"LIVE".equalsIgnoreCase(match.getStatus())) {
            activeMatchId.compareAndSet(runningMatchId, 0);
            return;
        }

        List<Ball> previousBalls =
                ballRepository.findByMatch_IdOrderBySeqAsc(match.getId());

        int innings = match.getInnings();

        // Stored deliveries are the source of truth.
        int firstInningsRuns = previousBalls.stream()
                .filter(b -> Objects.equals(b.getInnings(), 1))
                .mapToInt(b -> safe(b.getTotalRuns()))
                .sum();

        int currentInningsRuns = previousBalls.stream()
                .filter(b -> Objects.equals(b.getInnings(), innings))
                .mapToInt(b -> safe(b.getTotalRuns()))
                .sum();

        int currentInningsWickets = (int) previousBalls.stream()
                .filter(b -> Objects.equals(b.getInnings(), innings))
                .filter(Ball::isWicket)
                .count();

        int currentInningsLegalBalls = (int) previousBalls.stream()
                .filter(b -> Objects.equals(b.getInnings(), innings))
                .filter(Ball::isLegalBall)
                .count();

        // Synchronize Match counters with stored delivery records.
        match.setTotalRuns(currentInningsRuns);
        match.setWickets(currentInningsWickets);
        match.setLegalBalls(currentInningsLegalBalls);

        boolean inningsEnded =
                currentInningsWickets >= 10 ||
                        currentInningsLegalBalls >= 120;

        if (inningsEnded && innings == 1) {

            predictionService.voidPendingPredictionsForInnings(
                    match.getId(), 1);

            match.setInnings(2);
            match.setLegalBalls(0);
            match.setTotalRuns(0);
            match.setWickets(0);

            matchRepository.save(match);
            return;
        }

        if (inningsEnded && innings == 2) {

            predictionService.voidPendingPredictionsForInnings(
                    match.getId(), 2);

            match.setStatus("COMPLETED");
            matchRepository.save(match);

            activeMatchId.compareAndSet(runningMatchId, 0);
            return;
        }

        Long lastSequence = ballRepository
                .findTopByMatch_IdOrderBySeqDesc(match.getId())
                .map(Ball::getSeq)
                .orElse(0L);

        long nextSequence = lastSequence + 1;

        // Determine the next over from stored legal deliveries.
        int overNumber = (currentInningsLegalBalls / 6) + 1;

        long legalDeliveriesInOver = previousBalls.stream()
                .filter(b -> Objects.equals(b.getInnings(), innings))
                .filter(b -> Objects.equals(b.getOverNumber(), overNumber))
                .filter(Ball::isLegalBall)
                .count();

        Ball ball = new Ball();

        ball.setMatch(match);
        ball.setSeq(nextSequence);
        ball.setInnings(innings);
        ball.setOverNumber(overNumber);
        ball.setDeliveryNumber((int) legalDeliveriesInOver + 1);

        ball.setBatsman("Batter " + ((nextSequence % 2) + 1));
        ball.setBowler("Bowler " + (((overNumber - 1) % 5) + 1));

        int outcome = random.nextInt(100);

        boolean legalBall = outcome < 90;

        int runsOffBat = 0;
        int extras = 0;
        boolean wicket = false;
        String extraType = null;

        if (!legalBall) {

            extras = 1;
            extraType = outcome < 95 ? "WIDE" : "NO_BALL";

        } else {

            int runs = random.nextInt(100);

            if (runs < 35) {
                runsOffBat = 0;
            } else if (runs < 65) {
                runsOffBat = 1;
            } else if (runs < 80) {
                runsOffBat = 2;
            } else if (runs < 84) {
                runsOffBat = 3;
            } else if (runs < 96) {
                runsOffBat = 4;
            } else {
                runsOffBat = 6;
            }

            wicket = random.nextInt(100) < 5;
        }

        ball.setLegalBall(legalBall);
        ball.setRunsOffBat(runsOffBat);
        ball.setExtras(extras);
        ball.setTotalRuns(runsOffBat + extras);
        ball.setWicket(wicket);
        ball.setExtraType(extraType);

        Ball savedBall = ballRepository.save(ball);

        // Update counters from the same stored-delivery calculation.
        int updatedRuns = currentInningsRuns + savedBall.getTotalRuns();
        int updatedWickets = currentInningsWickets
                + (savedBall.isWicket() ? 1 : 0);
        int updatedLegalBalls = currentInningsLegalBalls
                + (savedBall.isLegalBall() ? 1 : 0);

        match.setTotalRuns(updatedRuns);
        match.setWickets(updatedWickets);
        match.setLegalBalls(updatedLegalBalls);

        boolean targetReached =
                innings == 2 && updatedRuns > firstInningsRuns;

        boolean currentInningsCompleted =
                updatedWickets >= 10 || updatedLegalBalls >= 120;

        boolean matchCompleted =
                innings == 2 &&
                        (targetReached || currentInningsCompleted);

        if (matchCompleted) {
            match.setStatus("COMPLETED");
        }

        matchRepository.save(match);

        if (legalBall && legalDeliveriesInOver + 1 == 6) {

            ballRepository.flush();

            predictionService.settleOver(
                    match.getId(),
                    savedBall.getInnings(),
                    savedBall.getOverNumber());
        }

        if (matchCompleted) {
            ballRepository.flush();

            predictionService.voidPendingPredictionsForInnings(
                    match.getId(),
                    innings);
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        ballWebSocketPublisher.broadcastBall(savedBall);
                    }
                });

        if (matchCompleted) {
            activeMatchId.compareAndSet(runningMatchId, 0);
        }
    }

    private int safe(Integer value) {
        return value == null ? 0 : value;
    }
}