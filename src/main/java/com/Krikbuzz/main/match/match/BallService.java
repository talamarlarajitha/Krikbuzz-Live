package com.Krikbuzz.main.match.match;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.HashMap;
import java.util.Map;

@Service
public class BallService {

    private final BallRepository ballRepository;
    private final MatchRepository matchRepository;

    public BallService(
            BallRepository ballRepository,
            MatchRepository matchRepository) {
        this.ballRepository = ballRepository;
        this.matchRepository = matchRepository;
    }

    @Transactional
    public Ball saveBall(Long matchId, Ball ball) {

        if (ball == null) {
            throw new IllegalArgumentException("Ball data is required");
        }

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Match not found"));

        if (ball.getSeq() == null || ball.getSeq() <= 0) {
            throw new IllegalArgumentException(
                    "Ball sequence must be greater than zero");
        }

        if (ballRepository.existsByMatch_IdAndSeq(
                matchId, ball.getSeq())) {
            throw new IllegalArgumentException(
                    "This ball sequence already exists");
        }

        ball.setMatch(match);

        return ballRepository.save(ball);
    }

    @Transactional(readOnly = true)
    public List<Ball> getAllBalls(Long matchId) {

        if (!matchRepository.existsById(matchId)) {
            throw new IllegalArgumentException("Match not found");
        }

        List<Ball> balls =
                ballRepository.findByMatch_IdOrderBySeqAsc(matchId);

        correctDeliveryNumbers(balls);

        return balls;
    }

    @Transactional(readOnly = true)
    public List<Ball> getBallsSince(Long matchId, Long since) {

        if (!matchRepository.existsById(matchId)) {
            throw new IllegalArgumentException("Match not found");
        }

        if (since == null || since < 0) {
            since = 0L;
        }

        // Load complete history to calculate correct delivery numbers.
        List<Ball> allBalls =
                ballRepository.findByMatch_IdOrderBySeqAsc(matchId);

        correctDeliveryNumbers(allBalls);

        // Return only balls after the requested sequence.
        Long lastSequence = since;

        return allBalls.stream()
                .filter(ball -> ball.getSeq() > lastSequence)
                .toList();
    }

    private void correctDeliveryNumbers(List<Ball> balls) {

        Map<String, Integer> legalBallCounts = new HashMap<>();

        for (Ball ball : balls) {

            String key = ball.getInnings()
                    + "-" + ball.getOverNumber();

            int legalBalls =
                    legalBallCounts.getOrDefault(key, 0);

            // Extras retain the number of the next legal delivery.
            ball.setDeliveryNumber(legalBalls + 1);

            if (ball.isLegalBall()) {
                legalBallCounts.put(key, legalBalls + 1);
            }
        }
    }
}