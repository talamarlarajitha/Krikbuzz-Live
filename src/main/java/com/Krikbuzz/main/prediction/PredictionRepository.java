package com.Krikbuzz.main.prediction;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PredictionRepository
        extends JpaRepository<Prediction, Long> {

    boolean existsByMatch_IdAndUser_IdAndInningsAndOverNumber(
            Long matchId,
            Long userId,
            Integer innings,
            Integer overNumber
    );

    Optional<Prediction>
    findByMatch_IdAndUser_IdAndInningsAndOverNumber(
            Long matchId,
            Long userId,
            Integer innings,
            Integer overNumber
    );

    List<Prediction> findByMatch_IdAndInningsAndOverNumber(
            Long matchId,
            Integer innings,
            Integer overNumber
    );

    List<Prediction> findByMatch_IdAndInningsAndStatus(
            Long matchId,
            Integer innings,
            String status
    );

    @EntityGraph(attributePaths = "user")
    List<Prediction> findByStatus(String status);

    @EntityGraph(attributePaths = "match")
    List<Prediction> findByUser_IdOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = "user")
    List<Prediction> findByMatch_IdOrderByCreatedAtDesc(Long matchId);
}