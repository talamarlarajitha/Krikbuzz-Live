package com.Krikbuzz.main.match.match;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class GeminiCricketServiceTest {

    private final GeminiCricketService service =
            new GeminiCricketService(RestClient.builder(), "", "gemini-3.5-flash-lite");

    @Test
    void answerQuestion_returnsGroundedAnswersWithoutApiKey() {
        Match match = new Match();
        match.setTeamA("India");
        match.setTeamB("Australia");
        match.setStatus("LIVE");

        List<Ball> balls = List.of(
                ball(1, 1, 4, 0, 4, true, false, null, "Batter 1", "Bowler 1"),
                ball(1, 1, 0, 1, 1, false, false, "WIDE", "Batter 1", "Bowler 1"),
                ball(1, 1, 6, 0, 6, true, false, null, "Batter 2", "Bowler 1"),
                ball(1, 1, 0, 0, 0, true, true, null, "Batter 2", "Bowler 1")
        );

        String boundaries = service.answerQuestion(match, balls, "How many fours and sixes?");
        assertTrue(boundaries.contains("1 fours") && boundaries.contains("1 sixes"));

        String extras = service.answerQuestion(match, balls, "How many extras or wides?");
        assertTrue(extras.contains("1 total runs") && extras.contains("1 wide(s)"));

        String topBatter = service.answerQuestion(match, balls, "Who is the top batter?");
        assertTrue(topBatter.contains("Batter 2") && topBatter.contains("6 runs"));

        String topBowler = service.answerQuestion(match, balls, "Who is the top bowler?");
        assertTrue(topBowler.contains("Bowler 1") && topBowler.contains("1 wicket"));

        String rr = service.answerQuestion(match, balls, "What is the run rate?");
        assertTrue(rr.contains("run rate") && rr.contains("11 runs"));
    }

    @Test
    void answerQuestion_handlesEmptyBalls() {
        Match match = new Match();
        match.setTeamA("India");
        match.setTeamB("Australia");

        String answer = service.answerQuestion(match, List.of(), "How many runs?");
        assertTrue(answer.contains("No ball-by-ball data"));
    }

    private Ball ball(
            int innings,
            int over,
            int runsOffBat,
            int extras,
            int totalRuns,
            boolean legal,
            boolean wicket,
            String extraType,
            String batsman,
            String bowler) {
        Ball b = new Ball();
        b.setInnings(innings);
        b.setOverNumber(over);
        b.setRunsOffBat(runsOffBat);
        b.setExtras(extras);
        b.setTotalRuns(totalRuns);
        b.setLegalBall(legal);
        b.setWicket(wicket);
        b.setExtraType(extraType);
        b.setBatsman(batsman);
        b.setBowler(bowler);
        return b;
    }
}
