package com.Krikbuzz.main.prediction;

import com.Krikbuzz.main.match.match.Match;
import com.Krikbuzz.main.user.User;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "predictions",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_prediction_user_over",
                        columnNames = {"match_id", "user_id", "innings", "over_number"}
                )
        },
        indexes = {
                @Index(name = "idx_prediction_match_over",
                        columnList = "match_id, innings, over_number"),
                @Index(name = "idx_prediction_user",
                        columnList = "user_id")
        }
)
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private Integer innings;

    @Column(name = "over_number", nullable = false)
    private Integer overNumber;

    @Column(nullable = false, length = 10)
    private String predictedBucket;

    @Column(length = 10)
    private String actualBucket;

    @Column(nullable = false)
    private Integer points = 0;

    @Column(nullable = false)
    private String status = "PENDING";

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime settledAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }

    public Match getMatch() { return match; }
    public void setMatch(Match match) { this.match = match; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public Integer getInnings() { return innings; }
    public void setInnings(Integer innings) { this.innings = innings; }

    public Integer getOverNumber() { return overNumber; }
    public void setOverNumber(Integer overNumber) { this.overNumber = overNumber; }

    public String getPredictedBucket() { return predictedBucket; }
    public void setPredictedBucket(String predictedBucket) {
        this.predictedBucket = predictedBucket;
    }

    public String getActualBucket() { return actualBucket; }
    public void setActualBucket(String actualBucket) {
        this.actualBucket = actualBucket;
    }

    public Integer getPoints() { return points; }
    public void setPoints(Integer points) { this.points = points; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public LocalDateTime getSettledAt() { return settledAt; }
    public void setSettledAt(LocalDateTime settledAt) {
        this.settledAt = settledAt;
    }
}