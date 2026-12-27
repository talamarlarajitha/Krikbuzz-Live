package com.Krikbuzz.main.match.match;

import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class BallController {

    private final BallService ballService;

    public BallController(BallService ballService) {
        this.ballService = ballService;
    }

    @GetMapping("/{matchId}/balls")
    public BallListResponse getBalls(
            @PathVariable Long matchId,
            @RequestParam(defaultValue = "0") Long since) {

        List<BallResponse> balls = ballService
                .getBallsSince(matchId, since)
                .stream()
                .map(ball -> new BallResponse(
                        ball.getId(),
                        ball.getSeq(),
                        ball.getInnings(),
                        ball.getOverNumber(),
                        ball.getDeliveryNumber(),
                        ball.isLegalBall(),
                        ball.getRunsOffBat(),
                        ball.getExtras(),
                        ball.getTotalRuns(),
                        ball.isWicket(),
                        ball.getWicketType(),
                        ball.getExtraType(),
                        ball.getBatsman(),
                        ball.getBowler(),
                        generateCommentary(ball)
                ))
                .toList();

        return new BallListResponse(balls);
    }

    private String generateCommentary(Ball ball) {

        int runs = ball.getTotalRuns() == null
                ? 0 : ball.getTotalRuns();

        int batRuns = ball.getRunsOffBat() == null
                ? 0 : ball.getRunsOffBat();

        String extra = ball.getExtraType() == null
                ? "" : ball.getExtraType().toLowerCase();

        String batter = (ball.getBatsman() == null || ball.getBatsman().isBlank())
                ? "The batter" : ball.getBatsman();

        String bowler = (ball.getBowler() == null || ball.getBowler().isBlank())
                ? "the bowler" : ball.getBowler();

        if (ball.isWicket()) {
            String dismissal = (ball.getWicketType() == null || ball.getWicketType().isBlank())
                    ? "" : " (" + ball.getWicketType() + ")";
            return "WICKET! " + bowler + " strikes — " + batter + " is out" + dismissal + "!";
        }

        if (extra.contains("no_ball") || extra.contains("no ball")) {
            return "NO BALL! " + bowler + " oversteps. Extra run and another delivery.";
        }

        if (extra.contains("wide")) {
            return "WIDE! " + bowler + " drifts wide. Extra run added and ball to be re-bowled.";
        }

        if (batRuns == 6) {
            return "SIX! " + batter + " launches " + bowler + " over the boundary!";
        }

        if (batRuns == 4) {
            return "FOUR! " + batter + " strikes " + bowler + " cleanly to the boundary!";
        }

        if (runs == 0) {
            return "DOT BALL! Tight delivery from " + bowler + " to " + batter + ". No runs scored.";
        }

        if (runs == 1) {
            return batter + " takes a quick single off " + bowler + ". One run added.";
        }

        if (runs == 2) {
            return "Good running by " + batter + " off " + bowler + ". Two runs!";
        }

        if (runs == 3) {
            return "Three runs! Excellent running by " + batter + " off " + bowler + ".";
        }

        return runs + " runs scored by " + batter + " off " + bowler + ".";
    }

    public record BallListResponse(List<BallResponse> balls) {}

    public record BallResponse(
            Long id,
            Long seq,
            Integer innings,
            Integer overNumber,
            Integer deliveryNumber,
            boolean legalBall,
            Integer runsOffBat,
            Integer extras,
            Integer totalRuns,
            boolean wicket,
            String wicketType,
            String extraType,
            String batsman,
            String bowler,
            String commentary
    ) {}
}