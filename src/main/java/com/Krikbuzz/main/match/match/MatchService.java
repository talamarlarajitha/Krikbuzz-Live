package com.Krikbuzz.main.match.match;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class MatchService {

    private final MatchRepository matchRepository;

    public MatchService(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    public Match createMatch(String matchCode, String teamA, String teamB) {
        validateMatch(matchCode, teamA, teamB);

        String normalizedCode = matchCode.trim().toLowerCase();

        if (matchRepository.existsByMatchCode(normalizedCode)) {
            throw new IllegalStateException("Match already exists");
        }

        Match match = new Match();
        match.setMatchCode(normalizedCode);
        match.setTeamA(teamA.trim());
        match.setTeamB(teamB.trim());
        match.setStatus("UPCOMING");
        match.setInnings(1);
        match.setLegalBalls(0);
        match.setTotalRuns(0);
        match.setWickets(0);

        return matchRepository.save(match);
    }

    public Match createLiveDemoMatch(String matchCode, String teamA, String teamB) {
        Match match = createMatch(matchCode, teamA, teamB);
        match.setStatus("LIVE");
        return matchRepository.save(match);
    }

    private void validateMatch(String matchCode, String teamA, String teamB) {
        if (matchCode == null || matchCode.isBlank()) {
            throw new IllegalArgumentException("Match code is required");
        }

        if (teamA == null || teamA.isBlank()) {
            throw new IllegalArgumentException("Team A name is required");
        }

        if (teamB == null || teamB.isBlank()) {
            throw new IllegalArgumentException("Team B name is required");
        }

        if (teamA.trim().equalsIgnoreCase(teamB.trim())) {
            throw new IllegalArgumentException(
                    "Both teams must have different names"
            );
        }
    }

    @Transactional(readOnly = true)
    public Match getMatchByCode(String matchCode) {
        return matchRepository.findByMatchCode(
                matchCode.trim().toLowerCase()
        ).orElseThrow(() ->
                new IllegalArgumentException("Match not found")
        );
    }

    @Transactional(readOnly = true)
    public Match getMatchById(Long id) {
        return matchRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Match not found")
                );
    }

    @Transactional(readOnly = true)
    public List<Match> getAllMatches() {
        return matchRepository.findAll();
    }
}