package com.Krikbuzz.main.match.match;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "balls",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_match_ball_sequence",
                        columnNames = {"match_id", "seq"}
                )
        },
        indexes = {
                @Index(name = "idx_ball_match_seq", columnList = "match_id, seq")
        }
)
public class Ball {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(nullable = false)
    private Long seq;

    @Column(nullable = false)
    private Integer innings;

    @Column(name = "over_number", nullable = false)
    private Integer overNumber;

    @Column(name = "delivery_number", nullable = false)
    private Integer deliveryNumber;

    @Column(nullable = false)
    private boolean legalBall;

    @Column(nullable = false)
    private Integer runsOffBat = 0;

    @Column(nullable = false)
    private Integer extras = 0;

    @Column(name = "total_runs", nullable = false)
    private Integer totalRuns = 0;

    @Column(nullable = false)
    private boolean wicket = false;

    private String wicketType;

    private String extraType;

    private String batsman;

    private String bowler;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();

        if (runsOffBat == null) runsOffBat = 0;
        if (extras == null) extras = 0;
        if (totalRuns == null) totalRuns = 0;
    }

    public Long getId() {
        return id;
    }

    public Match getMatch() {
        return match;
    }

    public void setMatch(Match match) {
        this.match = match;
    }

    public Long getSeq() {
        return seq;
    }

    public void setSeq(Long seq) {
        this.seq = seq;
    }

    public Integer getInnings() {
        return innings;
    }

    public void setInnings(Integer innings) {
        this.innings = innings;
    }

    public Integer getOverNumber() {
        return overNumber;
    }

    public void setOverNumber(Integer overNumber) {
        this.overNumber = overNumber;
    }

    public Integer getDeliveryNumber() {
        return deliveryNumber;
    }

    public void setDeliveryNumber(Integer deliveryNumber) {
        this.deliveryNumber = deliveryNumber;
    }

    public boolean isLegalBall() {
        return legalBall;
    }

    public void setLegalBall(boolean legalBall) {
        this.legalBall = legalBall;
    }

    public Integer getRunsOffBat() {
        return runsOffBat;
    }

    public void setRunsOffBat(Integer runsOffBat) {
        this.runsOffBat = runsOffBat;
    }

    public Integer getExtras() {
        return extras;
    }

    public void setExtras(Integer extras) {
        this.extras = extras;
    }

    public Integer getTotalRuns() {
        return totalRuns;
    }

    public void setTotalRuns(Integer totalRuns) {
        this.totalRuns = totalRuns;
    }

    public boolean isWicket() {
        return wicket;
    }

    public void setWicket(boolean wicket) {
        this.wicket = wicket;
    }

    public String getWicketType() {
        return wicketType;
    }

    public void setWicketType(String wicketType) {
        this.wicketType = wicketType;
    }

    public String getExtraType() {
        return extraType;
    }

    public void setExtraType(String extraType) {
        this.extraType = extraType;
    }

    public String getBatsman() {
        return batsman;
    }

    public void setBatsman(String batsman) {
        this.batsman = batsman;
    }

    public String getBowler() {
        return bowler;
    }

    public void setBowler(String bowler) {
        this.bowler = bowler;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}