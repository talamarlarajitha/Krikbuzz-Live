package com.Krikbuzz.main.match.match;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MatchRepository extends JpaRepository<Match, Long> {

    Optional<Match> findByMatchCode(String matchCode);

    boolean existsByMatchCode(String matchCode);
}