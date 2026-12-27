package com.Krikbuzz.main.match.match;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BallRepository extends JpaRepository<Ball, Long> {

    List<Ball> findByMatch_IdOrderBySeqAsc(Long matchId);

    List<Ball> findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
            Long matchId,
            Long since
    );

    Optional<Ball> findTopByMatch_IdOrderBySeqDesc(Long matchId);

    boolean existsByMatch_IdAndSeq(Long matchId, Long seq);

    boolean existsByMatch_IdAndInningsAndOverNumber(
            Long matchId,
            Integer innings,
            Integer overNumber
    );

    List<Ball> findByMatch_IdAndInningsAndOverNumberOrderBySeqAsc(
            Long matchId,
            Integer innings,
            Integer overNumber
    );
}