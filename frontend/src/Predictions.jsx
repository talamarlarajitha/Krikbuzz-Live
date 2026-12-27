import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Client } from "@stomp/stompjs";
import "./Predictions.css";

const API = "http://localhost:8080/api";
const WS_URL = "ws://localhost:8080/ws";
const MAX_OVERS = 20;
const MAX_LEGAL_BALLS = MAX_OVERS * 6;
const MAX_WICKETS = 10;

export default function Predictions() {
    const [matches, setMatches] = useState([]);
    const [matchId, setMatchId] = useState("");
    const [history, setHistory] = useState([]);
    const [leaderboard, setLeaderboard] = useState([]);
    const [bucket, setBucket] = useState("");
    const [loading, setLoading] = useState(true);
    const [submitting, setSubmitting] = useState(false);
    const [message, setMessage] = useState("");
    const [error, setError] = useState("");

    const matchIdRef = useRef("");
    matchIdRef.current = matchId;

    const getToken = () => localStorage.getItem("token");

    const getHeaders = useCallback(() => ({
        "Content-Type": "application/json",
        Authorization: `Bearer ${getToken()}`
    }), []);

    const loadMatches = useCallback(async () => {
        const response = await fetch(`${API}/matches`, {
            headers: getHeaders()
        });

        if (!response.ok) {
            throw new Error(
                response.status === 401
                    ? "Your session expired. Please log in again."
                    : "Unable to load matches."
            );
        }

        const data = await response.json();
        const list = Array.isArray(data) ? data : [];

        setMatches(list);

        setMatchId(current => {
            if (current && list.some(match => String(match.id) === current)) {
                return current;
            }

            const liveMatch = list.find(
                match => String(match.status).toUpperCase() === "LIVE"
            );

            if (liveMatch) {
                return String(liveMatch.id);
            }

            return list.length > 0 ? String(list[0].id) : "";
        });

        return list;
    }, [getHeaders]);

    const loadHistory = useCallback(async () => {
        const response = await fetch(`${API}/predictions/me`, {
            headers: getHeaders()
        });

        if (!response.ok) {
            throw new Error(
                response.status === 401
                    ? "Your session expired. Please log in again."
                    : "Unable to load prediction history."
            );
        }

        const data = await response.json();
        setHistory(Array.isArray(data) ? data : []);
    }, [getHeaders]);

    const loadLeaderboard = useCallback(async (id) => {
        if (!id) {
            setLeaderboard([]);
            return;
        }

        const response = await fetch(
            `${API}/matches/${id}/leaderboard`,
            { headers: getHeaders() }
        );

        if (!response.ok) {
            throw new Error("Unable to load leaderboard.");
        }

        const data = await response.json();
        setLeaderboard(Array.isArray(data) ? data : []);
    }, [getHeaders]);

    const refreshData = useCallback(async (showLoading = false) => {
        try {
            if (showLoading) {
                setLoading(true);
            }
            setError("");

            if (!getToken()) {
                throw new Error("Please log in to access predictions.");
            }

            await Promise.all([loadMatches(), loadHistory()]);

            const activeId = matchIdRef.current;
            if (activeId) {
                await loadLeaderboard(activeId);
            }
        } catch (err) {
            setError(err.message);
        } finally {
            if (showLoading) {
                setLoading(false);
            }
        }
    }, [loadMatches, loadHistory, loadLeaderboard]);

    useEffect(() => {
        void refreshData(true);
    }, [refreshData]);

    useEffect(() => {
        if (matchId) {
            loadLeaderboard(matchId).catch(err => setError(err.message));
        } else {
            setLeaderboard([]);
        }
    }, [matchId, loadLeaderboard]);

    const selectedMatch = matches.find(
        match => String(match.id) === matchId
    );

    const isMatchLive =
        String(selectedMatch?.status || "").toUpperCase() === "LIVE";

    const legalBalls = selectedMatch?.legalBalls ?? 0;
    const wickets = selectedMatch?.wickets ?? 0;
    const innings = selectedMatch?.innings ?? 1;

    const isInningsComplete =
        legalBalls >= MAX_LEGAL_BALLS || wickets >= MAX_WICKETS;

    // If the current over has started, target the following over.
    const currentOver = Math.floor(legalBalls / 6) + 1;
    const targetOver =
        legalBalls % 6 === 0 ? currentOver : currentOver + 1;

    const canPredictOver =
        isMatchLive && !isInningsComplete && targetOver <= MAX_OVERS;

    // Keep match scores, history, and leaderboard synced during a live match.
    useEffect(() => {
        const token = getToken();
        if (!token || !matchId || !isMatchLive) {
            return undefined;
        }

        const client = new Client({
            brokerURL: WS_URL,
            reconnectDelay: 5000,
            connectHeaders: {
                Authorization: `Bearer ${token}`
            },
            onConnect: () => {
                client.subscribe(`/topic/matches/${matchId}`, (frame) => {
                    try {
                        const ball = JSON.parse(frame.body);
                        const overCompleted =
                            ball.legalBall && Number(ball.deliveryNumber) === 6;

                        void loadMatches();

                        if (overCompleted || ball.wicket) {
                            void loadHistory();
                            void loadLeaderboard(matchId);
                        }
                    } catch {
                        // Ignore malformed frames.
                    }
                });
            }
        });

        client.activate();

        return () => {
            void client.deactivate();
        };
    }, [matchId, isMatchLive, loadMatches, loadHistory, loadLeaderboard]);

    const matchLabels = useMemo(() => {
        const map = new Map();
        matches.forEach(match => {
            map.set(
                String(match.id),
                `${match.teamA} vs ${match.teamB}`
            );
        });
        return map;
    }, [matches]);

    const personalStats = useMemo(() => {
        let totalPoints = 0;
        let settled = 0;
        let exact = 0;

        history.forEach(item => {
            if (String(item.status).toUpperCase() === "SETTLED") {
                const points = Number(item.points) || 0;
                settled++;
                totalPoints += points;
                if (points === 10) {
                    exact++;
                }
            }
        });

        const accuracy =
            settled === 0
                ? 0
                : Math.round((exact * 10000) / settled) / 100;

        return { totalPoints, settled, exact, accuracy };
    }, [history]);

    const alreadyPredicted = history.some(
        item =>
            String(item.matchId) === matchId &&
            item.innings === innings &&
            item.over === targetOver
    );

    async function submitPrediction() {
        if (!bucket || !matchId || !canPredictOver) {
            setError("Please select a prediction bucket for an open over.");
            return;
        }

        try {
            setSubmitting(true);
            setError("");
            setMessage("");

            const response = await fetch(
                `${API}/matches/${matchId}/predictions`,
                {
                    method: "POST",
                    headers: getHeaders(),
                    body: JSON.stringify({
                        innings,
                        over: targetOver,
                        bucket
                    })
                }
            );

            const data = await response.json().catch(() => ({}));

            if (!response.ok) {
                const fallbackMessage =
                    response.status === 401
                        ? "Please log in again to submit predictions."
                        : response.status === 409
                            ? "Predictions are locked for this over, or you already submitted one."
                            : response.status === 400
                                ? "Invalid prediction details. Please check the match and over."
                                : "Prediction could not be submitted.";

                throw new Error(
                    data.message || data.error || fallbackMessage
                );
            }

            setMessage(
                `Prediction submitted for innings ${innings}, over ${targetOver}!`
            );
            setBucket("");

            await Promise.all([loadHistory(), loadLeaderboard(matchId)]);
        } catch (err) {
            setError(err.message);
        } finally {
            setSubmitting(false);
        }
    }

    const formatActualBucket = (item) => {
        if (item.actualBucket) return item.actualBucket;
        if (String(item.status).toUpperCase() === "VOID") {
            return "Void (incomplete)";
        }
        return "Pending";
    };

    if (loading) {
        return <div className="prediction-page">Loading predictions...</div>;
    }

    return (
        <div className="prediction-page">
            <div className="prediction-header">
                <div>
                    <h1>Next Over Predictions</h1>
                    <p>Predict the runs and earn points for every correct call.</p>
                </div>
                <button
                    onClick={() => void refreshData(false)}
                    className="prediction-refresh"
                >
                    Refresh
                </button>
            </div>

            {error && <div className="prediction-error">{error}</div>}
            {message && <div className="prediction-success">{message}</div>}

            <div className="prediction-stats-grid">
                <div className="prediction-stat-card">
                    <span>My Points</span>
                    <strong>{personalStats.totalPoints}</strong>
                </div>
                <div className="prediction-stat-card">
                    <span>Settled</span>
                    <strong>{personalStats.settled}</strong>
                </div>
                <div className="prediction-stat-card">
                    <span>Exact Calls</span>
                    <strong>{personalStats.exact}</strong>
                </div>
                <div className="prediction-stat-card">
                    <span>Accuracy</span>
                    <strong>{personalStats.accuracy}%</strong>
                </div>
            </div>

            {matches.length === 0 ? (
                <div className="prediction-panel">
                    No matches are available.
                </div>
            ) : (
                <>
                    <div className="prediction-panel">
                        <h2>Choose your match</h2>

                        <select
                            value={matchId}
                            onChange={e => {
                                setMatchId(e.target.value);
                                setBucket("");
                                setMessage("");
                                setError("");
                            }}
                        >
                            {matches.map(match => (
                                <option key={match.id} value={match.id}>
                                    {match.teamA} vs {match.teamB} ({match.status})
                                </option>
                            ))}
                        </select>

                        {selectedMatch && (
                            <div className="prediction-match-info">
                                <span>
                                    {selectedMatch.teamA} vs {selectedMatch.teamB}
                                </span>
                                <span>
                                    Status: {selectedMatch.status}
                                </span>
                                <span>
                                    Innings {innings} Score:{" "}
                                    {selectedMatch.totalRuns ?? 0}/
                                    {selectedMatch.wickets ?? 0}
                                </span>
                                <span>
                                    Overs: {Math.floor(legalBalls / 6)}.
                                    {legalBalls % 6}
                                </span>
                            </div>
                        )}
                    </div>

                    <div className="prediction-panel">
                        {!isMatchLive ? (
                            <>
                                <h2>Predictions Closed</h2>
                                <p className="prediction-note">
                                    This match is {selectedMatch?.status || "not live"}.
                                    Predictions are only accepted during live matches.
                                </p>
                            </>
                        ) : !canPredictOver ? (
                            <>
                                <h2>Innings Complete</h2>
                                <p className="prediction-note">
                                    No more overs are available to predict in innings {innings}.
                                    Any incomplete or unplayed overs are voided without penalty.
                                </p>
                            </>
                        ) : (
                            <>
                                <h2>
                                    Predict innings {innings}, over {targetOver} runs
                                </h2>
                                <p>
                                    Select one bucket before the first delivery of the over.
                                </p>

                                <div className="prediction-buckets">
                                    {["0-5", "6-10", "11+"].map(option => (
                                        <button
                                            key={option}
                                            className={
                                                bucket === option
                                                    ? "prediction-bucket selected"
                                                    : "prediction-bucket"
                                            }
                                            onClick={() => setBucket(option)}
                                            disabled={alreadyPredicted || submitting}
                                        >
                                            {option}
                                            <small>runs</small>
                                        </button>
                                    ))}
                                </div>

                                {alreadyPredicted ? (
                                    <p className="prediction-note">
                                        You have already submitted a prediction for innings{" "}
                                        {innings}, over {targetOver}.
                                    </p>
                                ) : (
                                    <button
                                        className="prediction-submit"
                                        onClick={submitPrediction}
                                        disabled={!bucket || submitting}
                                    >
                                        {submitting
                                            ? "Submitting..."
                                            : "Submit Prediction"}
                                    </button>
                                )}

                                <p className="prediction-note">
                                    Exact bucket: 10 points · Adjacent bucket: 3 points ·
                                    Incorrect: 0 points · Incomplete overs are voided
                                </p>
                            </>
                        )}
                    </div>

                    <div className="prediction-panel">
                        <h2>Leaderboard</h2>

                        {leaderboard.length === 0 ? (
                            <p>No predictions have been recorded for this match yet.</p>
                        ) : (
                            <div className="prediction-table-wrap">
                                <table className="prediction-table">
                                    <thead>
                                    <tr>
                                        <th>Rank</th>
                                        <th>Fan</th>
                                        <th>Points</th>
                                        <th>Exact</th>
                                        <th>Settled</th>
                                        <th>Accuracy</th>
                                    </tr>
                                    </thead>
                                    <tbody>
                                    {leaderboard.map((player, index) => (
                                        <tr key={player.userId}>
                                            <td>{index + 1}</td>
                                            <td>{player.name}</td>
                                            <td>{player.totalPoints}</td>
                                            <td>{player.exactPredictions}</td>
                                            <td>{player.settledPredictions}</td>
                                            <td>{player.accuracy}%</td>
                                        </tr>
                                    ))}
                                    </tbody>
                                </table>
                            </div>
                        )}
                    </div>
                </>
            )}

            <div className="prediction-panel">
                <h2>My Prediction History</h2>

                {history.length === 0 ? (
                    <p>You haven't submitted any predictions yet.</p>
                ) : (
                    <div className="prediction-table-wrap">
                        <table className="prediction-table">
                            <thead>
                            <tr>
                                <th>Match</th>
                                <th>Innings</th>
                                <th>Over</th>
                                <th>Your Prediction</th>
                                <th>Actual</th>
                                <th>Points</th>
                                <th>Status</th>
                            </tr>
                            </thead>
                            <tbody>
                            {history.map(item => {
                                const statusKey = String(
                                    item.status || "PENDING"
                                ).toLowerCase();

                                return (
                                    <tr key={item.id}>
                                        <td>
                                            {matchLabels.get(String(item.matchId)) ||
                                                `Match #${item.matchId}`}
                                        </td>
                                        <td>{item.innings}</td>
                                        <td>{item.over}</td>
                                        <td>{item.predictedBucket}</td>
                                        <td>{formatActualBucket(item)}</td>
                                        <td>{item.points}</td>
                                        <td>
                                            <span
                                                className={`prediction-status-badge status-${statusKey}`}
                                            >
                                                {item.status}
                                            </span>
                                        </td>
                                    </tr>
                                );
                            })}
                            </tbody>
                        </table>
                    </div>
                )}
            </div>
        </div>
    );
}