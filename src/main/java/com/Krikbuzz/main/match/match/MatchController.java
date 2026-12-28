package com.Krikbuzz.main.match.match;

import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private static final int RECENT_COMPLETED_LIMIT = 10;

    private final MatchService matchService;
    private final BallService ballService;
    private final GeminiCricketService geminiCricketService;

    public MatchController(
            MatchService matchService,
            BallService ballService,
            GeminiCricketService geminiCricketService) {
        this.matchService = matchService;
        this.ballService = ballService;
        this.geminiCricketService = geminiCricketService;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/admin/demo")
    public ResponseEntity<MatchResponse> createLiveDemoMatch(
            @RequestBody CreateMatchRequest request) {

        if (request == null) {
            return ResponseEntity.badRequest().build();
        }

        Match match = matchService.createLiveDemoMatch(
                request.matchCode(),
                request.teamA(),
                request.teamB()
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(toResponse(match));
    }

    public record CreateMatchRequest(
            String matchCode,
            String teamA,
            String teamB
    ) {}

    @GetMapping
    public ResponseEntity<List<MatchResponse>> getAllMatches() {

        List<Match> all = matchService.getAllMatches();

        // Live and upcoming matches first
        List<Match> current = all.stream()
                .filter(m -> !"COMPLETED".equalsIgnoreCase(m.getStatus()))
                .toList();

        // Only the 10 most recent completed matches, so the list stays short
        // (the always-live keeper creates a new match after each one ends)
        List<Match> recentCompleted = all.stream()
                .filter(m -> "COMPLETED".equalsIgnoreCase(m.getStatus()))
                .sorted(Comparator.comparing(Match::getId).reversed())
                .limit(RECENT_COMPLETED_LIMIT)
                .toList();

        List<MatchResponse> matches = new ArrayList<>();
        current.forEach(m -> matches.add(toResponse(m)));
        recentCompleted.forEach(m -> matches.add(toResponse(m)));

        return ResponseEntity.ok(matches);
    }

    @GetMapping("/{id}")
    public ResponseEntity<MatchResponse> getMatchById(
            @PathVariable Long id) {

        Match match = matchService.getMatchById(id);
        return ResponseEntity.ok(toResponse(match));
    }

    @PostMapping("/{id}/ask")
    public ResponseEntity<AskResponse> askMatch(
            @PathVariable Long id,
            @RequestBody AskRequest request) {

        Match match;
        try {
            match = matchService.getMatchById(id);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Match not found.");
        }

        if (request == null || request.question() == null
                || request.question().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(new AskResponse("Please enter a question."));
        }

        List<Ball> balls = ballService.getAllBalls(id);
        String answer = geminiCricketService.answerQuestion(
                match, balls, request.question());

        return ResponseEntity.ok(new AskResponse(answer));
    }

    @GetMapping("/{id}/summary")
    public ResponseEntity<MatchSummaryResponse> getMatchSummary(
            @PathVariable Long id) {

        Match match = matchService.getMatchById(id);

        List<Ball> balls = ballService.getAllBalls(id)
                .stream()
                .sorted(Comparator.comparing(
                        Ball::getSeq,
                        Comparator.nullsLast(Long::compareTo)
                ))
                .toList();

        if (balls.isEmpty()) {
            return ResponseEntity.ok(
                    new MatchSummaryResponse(
                            id,
                            match.getTeamA(),
                            match.getTeamB(),
                            match.getStatus(),
                            0,
                            0,
                            List.of(),
                            List.of(),
                            List.of(),
                            List.of(),
                            List.of(),
                            "No recorded deliveries are available for this match."
                    )
            );
        }

        int totalRuns = balls.stream()
                .mapToInt(ball -> safe(ball.getTotalRuns()))
                .sum();

        int totalWickets = (int) balls.stream()
                .filter(Ball::isWicket)
                .count();

        int totalFours = (int) balls.stream()
                .filter(ball -> safe(ball.getRunsOffBat()) == 4)
                .count();

        int totalSixes = (int) balls.stream()
                .filter(ball -> safe(ball.getRunsOffBat()) == 6)
                .count();

        Map<Integer, List<Ball>> inningsGroups = balls.stream()
                .collect(Collectors.groupingBy(
                        ball -> safe(ball.getInnings()),
                        TreeMap::new,
                        Collectors.toList()
                ));

        List<InningsSummary> inningsSummaries = new ArrayList<>();
        List<PlayerSummary> battingSummaries = new ArrayList<>();
        List<PlayerSummary> bowlingSummaries = new ArrayList<>();
        List<String> highlights = new ArrayList<>();
        List<String> turningPoints = new ArrayList<>();

        for (Map.Entry<Integer, List<Ball>> entry
                : inningsGroups.entrySet()) {

            int inningsNumber = entry.getKey();
            List<Ball> inningsBalls = entry.getValue();

            int runs = inningsBalls.stream()
                    .mapToInt(ball -> safe(ball.getTotalRuns()))
                    .sum();

            int wickets = (int) inningsBalls.stream()
                    .filter(Ball::isWicket)
                    .count();

            int legalBalls = (int) inningsBalls.stream()
                    .filter(Ball::isLegalBall)
                    .count();

            double runRate = calculateRunRate(runs, legalBalls);

            inningsSummaries.add(new InningsSummary(
                    inningsNumber,
                    runs,
                    wickets,
                    legalBalls / 6,
                    legalBalls % 6,
                    runRate
            ));

            highlights.add(
                    "Innings " + inningsNumber + " recorded "
                            + runs + " runs and " + wickets + " wickets."
            );

            Map<String, List<Ball>> battingGroups =
                    inningsBalls.stream()
                            .filter(ball -> hasName(ball.getBatsman()))
                            .collect(Collectors.groupingBy(
                                    Ball::getBatsman,
                                    TreeMap::new,
                                    Collectors.toList()
                            ));

            for (Map.Entry<String, List<Ball>> player
                    : battingGroups.entrySet()) {

                List<Ball> playerBalls = player.getValue();

                int playerRuns = playerBalls.stream()
                        .mapToInt(ball -> safe(ball.getRunsOffBat()))
                        .sum();

                int playerFours = (int) playerBalls.stream()
                        .filter(ball -> safe(ball.getRunsOffBat()) == 4)
                        .count();

                int playerSixes = (int) playerBalls.stream()
                        .filter(ball -> safe(ball.getRunsOffBat()) == 6)
                        .count();

                // Wides do not count as deliveries faced by a batter in cricket.
                int ballsFaced = (int) playerBalls.stream()
                        .filter(ball -> ball.getExtraType() == null
                                || !"WIDE".equalsIgnoreCase(ball.getExtraType()))
                        .count();

                battingSummaries.add(new PlayerSummary(
                        inningsNumber,
                        player.getKey(),
                        playerRuns,
                        ballsFaced,
                        playerFours,
                        playerSixes,
                        null,
                        null,
                        null
                ));
            }

            Map<String, List<Ball>> bowlingGroups =
                    inningsBalls.stream()
                            .filter(ball -> hasName(ball.getBowler()))
                            .collect(Collectors.groupingBy(
                                    Ball::getBowler,
                                    TreeMap::new,
                                    Collectors.toList()
                            ));

            for (Map.Entry<String, List<Ball>> player
                    : bowlingGroups.entrySet()) {

                List<Ball> playerBalls = player.getValue();

                int conceded = playerBalls.stream()
                        .mapToInt(ball -> safe(ball.getTotalRuns()))
                        .sum();

                int bowlerLegalBalls = (int) playerBalls.stream()
                        .filter(Ball::isLegalBall)
                        .count();

                int observedWickets = (int) playerBalls.stream()
                        .filter(Ball::isWicket)
                        .count();

                bowlingSummaries.add(new PlayerSummary(
                        inningsNumber,
                        player.getKey(),
                        null,
                        null,
                        null,
                        null,
                        conceded,
                        bowlerLegalBalls / 6,
                        observedWickets
                ));
            }

            int standRuns = 0;
            int standNumber = 1;
            int runningScore = 0;

            for (Ball ball : inningsBalls) {

                standRuns += safe(ball.getTotalRuns());
                runningScore += safe(ball.getTotalRuns());

                if (ball.isWicket()) {
                    highlights.add(
                            "Innings " + inningsNumber
                                    + ": wicket " + standNumber
                                    + " fell at " + runningScore
                                    + " total innings runs. "
                                    + "Runs accumulated since the previous "
                                    + "wicket: " + standRuns + "."
                    );

                    standRuns = 0;
                    standNumber++;
                }
            }

            Map<Integer, List<Ball>> overGroups =
                    inningsBalls.stream()
                            .collect(Collectors.groupingBy(
                                    ball -> safe(ball.getOverNumber()),
                                    TreeMap::new,
                                    Collectors.toList()
                            ));

            for (Map.Entry<Integer, List<Ball>> overEntry
                    : overGroups.entrySet()) {

                List<Ball> overBalls = overEntry.getValue();

                int overRuns = overBalls.stream()
                        .mapToInt(ball -> safe(ball.getTotalRuns()))
                        .sum();

                int overWickets = (int) overBalls.stream()
                        .filter(Ball::isWicket)
                        .count();

                if (overRuns >= 12) {
                    turningPoints.add(
                            "Innings " + inningsNumber
                                    + ", Over " + overEntry.getKey()
                                    + ": " + overRuns
                                    + " runs scored."
                    );
                }

                if (overWickets > 0) {
                    turningPoints.add(
                            "Innings " + inningsNumber
                                    + ", Over " + overEntry.getKey()
                                    + ": " + overWickets
                                    + " wicket(s) fell."
                    );
                }
            }
        }

        highlights.add(
                "Recorded boundaries: " + totalFours
                        + " fours and " + totalSixes + " sixes."
        );

        String summaryText =
                "The recorded match data contains " + totalRuns
                        + " runs and " + totalWickets
                        + " wickets across " + inningsGroups.size()
                        + " innings. This summary is calculated from "
                        + "stored ball-by-ball records.";

        return ResponseEntity.ok(
                new MatchSummaryResponse(
                        id,
                        match.getTeamA(),
                        match.getTeamB(),
                        match.getStatus(),
                        totalRuns,
                        totalWickets,
                        inningsSummaries,
                        battingSummaries,
                        bowlingSummaries,
                        highlights,
                        turningPoints,
                        summaryText
                )
        );
    }

    private MatchResponse toResponse(Match match) {

        List<Ball> balls = ballService.getAllBalls(match.getId());

        InningsStats first = getInningsStats(balls, 1);
        InningsStats second = getInningsStats(balls, 2);

        double firstRunRate = calculateRunRate(
                first.runs(), first.legalBalls());

        double secondRunRate = calculateRunRate(
                second.runs(), second.legalBalls());

        double currentRunRate = calculateRunRate(
                match.getTotalRuns(), match.getLegalBalls());

        String winner = null;
        String result = null;

        if ("COMPLETED".equalsIgnoreCase(match.getStatus())
                && first.runs() != null
                && second.runs() != null) {

            if (first.runs() > second.runs()) {

                winner = match.getTeamA();
                result = winner + " won by "
                        + (first.runs() - second.runs()) + " runs.";

            } else if (second.runs() > first.runs()) {

                winner = match.getTeamB();
                result = winner + " won by "
                        + (10 - second.wickets()) + " wickets.";

            } else {
                result = "Match tied.";
            }
        }

        return new MatchResponse(
                match.getId(),
                match.getMatchCode(),
                match.getTeamA(),
                match.getTeamB(),
                match.getStatus(),
                match.getInnings(),
                match.getLegalBalls(),
                match.getTotalRuns(),
                match.getWickets(),
                first.runs(),
                first.wickets(),
                first.legalBalls(),
                second.runs(),
                second.wickets(),
                second.legalBalls(),
                currentRunRate,
                firstRunRate,
                secondRunRate,
                winner,
                result
        );
    }

    private InningsStats getInningsStats(
            List<Ball> balls,
            int inningsNumber) {

        List<Ball> inningsBalls = balls.stream()
                .filter(ball -> safe(ball.getInnings()) == inningsNumber)
                .toList();

        if (inningsBalls.isEmpty()) {
            return new InningsStats(null, null, null);
        }

        int runs = inningsBalls.stream()
                .mapToInt(ball -> safe(ball.getTotalRuns()))
                .sum();

        int wickets = (int) inningsBalls.stream()
                .filter(Ball::isWicket)
                .count();

        int legalBalls = (int) inningsBalls.stream()
                .filter(Ball::isLegalBall)
                .count();

        return new InningsStats(runs, wickets, legalBalls);
    }

    private double calculateRunRate(Integer runs, Integer legalBalls) {

        if (runs == null || legalBalls == null || legalBalls == 0) {
            return 0.0;
        }

        return round((runs * 6.0) / legalBalls);
    }

    private int safe(Integer value) {
        return value == null ? 0 : value;
    }

    private boolean hasName(String value) {
        return value != null && !value.isBlank();
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public record AskRequest(String question) {}

    public record AskResponse(String answer) {}

    public record MatchResponse(
            Long id,
            String matchCode,
            String teamA,
            String teamB,
            String status,
            Integer innings,
            Integer legalBalls,
            Integer totalRuns,
            Integer wickets,
            Integer firstInningsRuns,
            Integer firstInningsWickets,
            Integer firstInningsLegalBalls,
            Integer secondInningsRuns,
            Integer secondInningsWickets,
            Integer secondInningsLegalBalls,
            Double currentRunRate,
            Double firstInningsRunRate,
            Double secondInningsRunRate,
            String winner,
            String result
    ) {}

    private record InningsStats(
            Integer runs,
            Integer wickets,
            Integer legalBalls
    ) {}

    public record InningsSummary(
            int innings,
            int runs,
            int wickets,
            int completedOvers,
            int remainingBalls,
            double runRate
    ) {}

    public record PlayerSummary(
            int innings,
            String player,
            Integer runs,
            Integer deliveriesRecorded,
            Integer fours,
            Integer sixes,
            Integer runsConceded,
            Integer legalOvers,
            Integer wicketsObserved
    ) {}

    public record MatchSummaryResponse(
            Long matchId,
            String teamA,
            String teamB,
            String status,
            int totalRuns,
            int totalWickets,
            List<InningsSummary> innings,
            List<PlayerSummary> batting,
            List<PlayerSummary> bowling,
            List<String> highlights,
            List<String> turningPoints,
            String summary
    ) {}
}