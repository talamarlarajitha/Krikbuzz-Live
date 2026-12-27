package com.Krikbuzz.main.match.match;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class MatchDataInitializer implements CommandLineRunner {

    private final MatchRepository matchRepository;

    public MatchDataInitializer(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    @Override
    public void run(String... args) {

        if (matchRepository.existsByMatchCode("demo")) {
            System.out.println("Krikbuzz demo match already exists.");
            return;
        }

        Match match = new Match();

        match.setMatchCode("demo");
        match.setTeamA("India");
        match.setTeamB("Australia");
        match.setStatus("LIVE");
        match.setInnings(1);
        match.setLegalBalls(0);
        match.setTotalRuns(0);
        match.setWickets(0);

        matchRepository.save(match);

        System.out.println("Krikbuzz demo match created successfully!");
    }
}