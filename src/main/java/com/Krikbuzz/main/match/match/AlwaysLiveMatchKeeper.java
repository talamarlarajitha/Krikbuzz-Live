package com.Krikbuzz.main.match.match;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Keeps one match live at all times.
 * Every 15 seconds: if no simulation is running, it starts one on a LIVE match.
 * When a match finishes (COMPLETED), a new LIVE match is created and started,
 * so the site always shows a live game. Also restarts after Render wakes up.
 * Turn off with ALWAYS_LIVE_MATCH=false.
 */
@Component
public class AlwaysLiveMatchKeeper {

    private static final Logger log = LoggerFactory.getLogger(AlwaysLiveMatchKeeper.class);

    private static final String[][] FIXTURES = {
            {"India", "Australia"},
            {"England", "South Africa"},
            {"India", "Pakistan"},
            {"New Zealand", "Sri Lanka"},
            {"Australia", "England"},
            {"West Indies", "Bangladesh"}
    };

    private final MatchRepository matchRepository;
    private final MatchSimulatorService simulatorService;
    private final boolean enabled;

    public AlwaysLiveMatchKeeper(
            MatchRepository matchRepository,
            MatchSimulatorService simulatorService,
            @Value("${always-live-match:${ALWAYS_LIVE_MATCH:true}}") boolean enabled) {
        this.matchRepository = matchRepository;
        this.simulatorService = simulatorService;
        this.enabled = enabled;
    }

    @Scheduled(initialDelay = 10000, fixedDelay = 15000)
    public void keepOneMatchLive() {

        if (!enabled || simulatorService.getActiveMatchId() != null) {
            return;
        }

        try {
            List<Match> live = matchRepository.findByStatusIgnoreCaseOrderByIdAsc("LIVE");

            Match match = live.isEmpty() ? createNewLiveMatch() : live.get(0);

            simulatorService.startSimulation(match.getId());
            log.info("Always-live: simulating match {} ({} vs {})",
                    match.getId(), match.getTeamA(), match.getTeamB());

        } catch (Exception e) {
            log.warn("Always-live: could not start a match: {}", e.getMessage());
        }
    }

    private Match createNewLiveMatch() {

        long count = matchRepository.count();
        String[] teams = FIXTURES[(int) (count % FIXTURES.length)];

        Match match = new Match();
        match.setMatchCode("live-" + System.currentTimeMillis());
        match.setTeamA(teams[0]);
        match.setTeamB(teams[1]);
        match.setStatus("LIVE");
        match.setInnings(1);
        match.setLegalBalls(0);
        match.setTotalRuns(0);
        match.setWickets(0);

        return matchRepository.save(match);
    }
}
