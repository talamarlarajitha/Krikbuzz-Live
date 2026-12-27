import React, { useEffect, useState, useRef } from "react";
import { Client } from "@stomp/stompjs";
import "./LiveMatches.css";

const API_URL = "http://localhost:8080";
const WS_URL = "ws://localhost:8080/ws";

function LiveMatches() {
    const [matches, setMatches] = useState([]);
    const [realMatches, setRealMatches] = useState([]);
    const [balls, setBalls] = useState({});

    const [selectedMatch, setSelectedMatch] = useState(null);
    const [selectedRealMatch, setSelectedRealMatch] = useState(null);

    const [loading, setLoading] = useState(true);
    const [realLoading, setRealLoading] = useState(true);

    const [error, setError] = useState("");
    const [realError, setRealError] = useState("");

    const [connectionStatus, setConnectionStatus] =
        useState("Connecting...");

    // M3: Sequence tracking and recovery.
    const lastSeqRef = useRef({});
    const ballsRef = useRef({});
    const recoveryBufferRef = useRef({});
    const recoveringMatchesRef = useRef({});

    // Prevent overlapping scoreboard requests.
    const matchesFetchInFlightRef = useRef(false);
    const matchesFetchPendingRef = useRef(false);

    // Add only continuous ball sequences.
    const addBallsInOrder = (matchId, incomingBalls) => {
        const current = ballsRef.current[matchId] || [];
        let lastSeq = lastSeqRef.current[matchId] || 0;

        const merged = new Map();

        [...current, ...incomingBalls].forEach((ball) => {
            const seq = Number(ball.seq);

            if (Number.isFinite(seq) && seq > 0) {
                merged.set(seq, ball);
            }
        });

        const ordered = Array.from(merged.values())
            .sort((a, b) => Number(a.seq) - Number(b.seq));

        const accepted = [];

        for (const ball of ordered) {
            const seq = Number(ball.seq);

            if (seq <= lastSeq) continue;

            if (seq !== lastSeq + 1) break;

            accepted.push(ball);
            lastSeq = seq;
        }

        if (accepted.length > 0) {
            lastSeqRef.current[matchId] = lastSeq;

            const recent = [...current, ...accepted].slice(-12);

            ballsRef.current[matchId] = recent;

            setBalls((previous) => ({
                ...previous,
                [matchId]: recent
            }));
        }

        return lastSeq;
    };

    // Fetch missed balls from the backend.
    const recoverMissedBalls = async (matchId) => {
        const token = localStorage.getItem("token");

        if (!token) {
            throw new Error("Authentication required for ball recovery.");
        }

        const lastSeq = lastSeqRef.current[matchId] || 0;

        const response = await fetch(
            `${API_URL}/api/matches/${matchId}/balls?since=${lastSeq}`,
            {
                headers: {
                    Authorization: `Bearer ${token}`
                }
            }
        );

        if (!response.ok) {
            throw new Error("Unable to recover missed ball updates.");
        }

        const result = await response.json();

        return Array.isArray(result.balls) ? result.balls : [];
    };

    // Fetch demo matches without allowing older requests to overwrite newer data.
    const fetchMatches = async (showLoading = true) => {
        if (matchesFetchInFlightRef.current) {
            matchesFetchPendingRef.current = true;
            return;
        }

        matchesFetchInFlightRef.current = true;

        if (showLoading) setLoading(true);

        setError("");

        try {
            const token = localStorage.getItem("token");

            if (!token) {
                setError("Please log in to view matches.");
                return;
            }

            const response = await fetch(`${API_URL}/api/matches`, {
                headers: {
                    Authorization: `Bearer ${token}`
                }
            });

            if (!response.ok) {
                throw new Error("Unable to load demo matches.");
            }

            const data = await response.json();

            const matchList = Array.isArray(data)
                ? data
                : Array.isArray(data.matches)
                    ? data.matches
                    : [];

            setMatches(matchList);

            setSelectedMatch((previous) =>
                previous
                    ? matchList.find(
                    (match) => match.id === previous.id
                ) || null
                    : null
            );
        } catch (err) {
            setError(err.message || "Unable to load matches.");
        } finally {
            matchesFetchInFlightRef.current = false;

            if (showLoading) setLoading(false);

            if (matchesFetchPendingRef.current) {
                matchesFetchPendingRef.current = false;
                void fetchMatches(false);
            }
        }
    };

    // Fetch real cricket matches.
    const fetchRealMatches = async () => {
        setRealLoading(true);
        setRealError("");

        try {
            const token = localStorage.getItem("token");

            if (!token) {
                setRealError("Please log in to view real matches.");
                return;
            }

            const response = await fetch(
                `${API_URL}/api/cricket/real-matches`,
                {
                    headers: {
                        Authorization: `Bearer ${token}`
                    }
                }
            );

            if (!response.ok) {
                throw new Error("Unable to fetch real cricket matches.");
            }

            const result = await response.json();

            if (
                result.status &&
                result.status.toLowerCase() === "failure"
            ) {
                throw new Error(
                    result.reason || "CricketData API request failed."
                );
            }

            const matchList = Array.isArray(result.data)
                ? result.data
                : [];

            setRealMatches(matchList);

            setSelectedRealMatch((previous) =>
                previous
                    ? matchList.find(
                    (match) => match.id === previous.id
                ) || null
                    : null
            );
        } catch (err) {
            setRealError(
                err.message || "Unable to load real matches."
            );
        } finally {
            setRealLoading(false);
        }
    };

    // Initial loading.
    useEffect(() => {
        void fetchMatches();
        void fetchRealMatches();
    }, []);

    // Identify live demo matches.
    const liveMatchIds = matches
        .filter(
            (match) =>
                String(match.status).toUpperCase() === "LIVE"
        )
        .map((match) => String(match.id))
        .sort()
        .join(",");

    // M3: WebSocket connection and reliable sequence recovery.
    useEffect(() => {
        const liveMatchIdsList = liveMatchIds
            ? liveMatchIds.split(",")
            : [];

        if (liveMatchIdsList.length === 0) {
            setConnectionStatus("No live demo matches");
            return undefined;
        }

        const token = localStorage.getItem("token");

        if (!token) {
            setConnectionStatus("Authentication required");
            return undefined;
        }

        let active = true;
        const subscriptions = [];

        const client = new Client({
            brokerURL: WS_URL,
            reconnectDelay: 5000,

            connectHeaders: {
                Authorization: `Bearer ${token}`
            },

            onConnect: () => {
                if (!active) return;

                setConnectionStatus("Connected");

                liveMatchIdsList.forEach((matchId) => {
                    recoveryBufferRef.current[matchId] = [];
                    recoveringMatchesRef.current[matchId] = false;

                    // Subscribe before requesting missed deliveries.
                    const subscription = client.subscribe(
                        `/topic/matches/${matchId}`,
                        (message) => {
                            try {
                                const ball = JSON.parse(message.body);
                                const seq = Number(ball.seq);

                                if (
                                    !Number.isFinite(seq) ||
                                    seq <= 0
                                ) {
                                    return;
                                }

                                // Buffer live messages during recovery.
                                if (
                                    recoveringMatchesRef.current[matchId]
                                ) {
                                    recoveryBufferRef.current[matchId].push(ball);
                                    return;
                                }

                                const lastSeq =
                                    lastSeqRef.current[matchId] || 0;

                                // Ignore already processed deliveries.
                                if (seq <= lastSeq) return;

                                // A missing sequence requires recovery.
                                if (seq !== lastSeq + 1) {
                                    recoveryBufferRef.current[matchId] =
                                        recoveryBufferRef.current[matchId] || [];

                                    recoveryBufferRef.current[matchId].push(ball);

                                    void startRecovery(matchId);
                                    return;
                                }

                                // Process the next expected delivery.
                                addBallsInOrder(matchId, [ball]);

                                // Refresh the scoreboard.
                                void fetchMatches(false);

                            } catch (err) {
                                console.error(
                                    "Invalid ball update:",
                                    err
                                );
                            }
                        }
                    );

                    subscriptions.push(subscription);

                    // Begin recovery only after subscribing.
                    void startRecovery(matchId);
                });
            },

            onDisconnect: () => {
                if (active) {
                    setConnectionStatus("Disconnected");
                }
            },

            onWebSocketClose: () => {
                if (active) {
                    setConnectionStatus("Reconnecting...");
                }
            },

            onStompError: () => {
                if (active) {
                    setConnectionStatus("Connection error");
                }
            },

            onWebSocketError: () => {
                if (active) {
                    setConnectionStatus("WebSocket error");
                }
            }
        });

        // Recover missing balls and drain buffered live messages.
        async function startRecovery(matchId) {
            if (!active) return;

            if (recoveringMatchesRef.current[matchId]) return;

            recoveringMatchesRef.current[matchId] = true;

            try {
                let attempts = 0;

                while (active && attempts < 10) {
                    attempts++;

                    const previousLastSeq =
                        lastSeqRef.current[matchId] || 0;

                    const recovered =
                        await recoverMissedBalls(matchId);

                    if (!active) return;

                    // Include messages received while the request was running.
                    const buffered =
                        recoveryBufferRef.current[matchId] || [];

                    recoveryBufferRef.current[matchId] = [];

                    const combined = [...recovered, ...buffered];

                    addBallsInOrder(matchId, combined);

                    const currentLastSeq =
                        lastSeqRef.current[matchId] || 0;

                    // Keep any messages that still have not been processed.
                    const pending = combined.filter(
                        (ball) =>
                            Number(ball.seq) > currentLastSeq
                    );

                    recoveryBufferRef.current[matchId] = pending;

                    // No gap remains.
                    if (pending.length === 0) {
                        // Check whether any new messages arrived during recovery.
                        const latestBuffer =
                            recoveryBufferRef.current[matchId] || [];

                        if (latestBuffer.length === 0) {
                            break;
                        }

                        continue;
                    }

                    // No progress means the backend has not supplied
                    // the next required sequence yet.
                    if (currentLastSeq === previousLastSeq) {
                        throw new Error(
                            `Sequence recovery stopped at ${currentLastSeq}.`
                        );
                    }
                }

                if (!active) return;

                const remaining =
                    recoveryBufferRef.current[matchId] || [];

                if (remaining.length > 0) {
                    throw new Error(
                        "Some ball updates are still waiting for recovery."
                    );
                }

                void fetchMatches(false);

                setConnectionStatus("Connected");

            } catch (err) {
                console.error("Ball recovery failed:", err);

                if (active) {
                    setConnectionStatus("Ball recovery failed");
                }
            } finally {
                if (active) {
                    recoveringMatchesRef.current[matchId] = false;

                    // A message may have arrived just before recovery ended.
                    const pending =
                        recoveryBufferRef.current[matchId] || [];

                    if (pending.length > 0) {
                        void startRecovery(matchId);
                    }
                }
            }
        }

        void client.activate();

        return () => {
            active = false;

            subscriptions.forEach((subscription) => {
                subscription.unsubscribe();
            });

            liveMatchIdsList.forEach((matchId) => {
                recoveringMatchesRef.current[matchId] = false;
                recoveryBufferRef.current[matchId] = [];
            });

            void client.deactivate();
        };
    }, [liveMatchIds]);

    // Team names.
    const getTeamA = (match) =>
        match.teamA || match.team1 || "Team A";

    const getTeamB = (match) =>
        match.teamB || match.team2 || "Team B";

    // Overs calculation: only legal balls count.
    const getOvers = (legalBalls) => {
        if (legalBalls == null) return "0.0";

        const count = Number(legalBalls);

        if (!Number.isFinite(count) || count < 0) {
            return "0.0";
        }

        return `${Math.floor(count / 6)}.${count % 6}`;
    };

    // Score formatting.
    const getInningsScore = (runs, wickets) => {
        if (runs == null) return null;

        return `${runs}/${wickets ?? 0}`;
    };

    const getFirstInningsScore = (match) =>
        getInningsScore(
            match.firstInningsRuns,
            match.firstInningsWickets
        );

    const getSecondInningsScore = (match) =>
        getInningsScore(
            match.secondInningsRuns,
            match.secondInningsWickets
        );

    const getSecondInningsLabel = (match) => {
        const score = getSecondInningsScore(match);

        if (score) return score;

        if (
            String(match.status).toUpperCase() === "LIVE" &&
            Number(match.innings) === 1
        ) {
            return "Yet to bat";
        }

        if (
            String(match.status).toUpperCase() === "COMPLETED"
        ) {
            return "No second-innings data";
        }

        return "Waiting";
    };

    // Demo match selection.
    const openMatch = (match) => {
        setSelectedMatch(match);
    };

    const closeMatch = () => {
        setSelectedMatch(null);
    };

    // Real match selection.
    const openRealMatch = (match) => {
        setSelectedRealMatch(match);
    };

    const closeRealMatch = () => {
        setSelectedRealMatch(null);
    };

    // Recent ball feed.
    const renderBallFeed = (match) => {
        const matchBalls = balls[String(match.id)] || [];

        return (
            <div className="ball-feed">
                <h3>Recent Ball Updates</h3>

                {matchBalls.length === 0 && (
                    <p className="no-balls">
                        No new ball updates received yet.
                    </p>
                )}

                {matchBalls.slice().reverse().map((ball) => (
                    <div
                        className="ball-item"
                        key={ball.seq}
                    >
                        <span>
                            Innings {ball.innings} · Over{" "}
                            {ball.overNumber}.{ball.deliveryNumber}
                        </span>

                        <strong>
                            {ball.wicket
                                ? "WICKET"
                                : `${ball.totalRuns} RUN${
                                    ball.totalRuns === 1 ? "" : "S"
                                }`}
                        </strong>

                        <span>
                            {ball.extraType ||
                                (ball.legalBall ? "Legal" : "Extra")}
                        </span>
                    </div>
                ))}
            </div>
        );
    };

    // Refresh both match lists.
    const refreshAllMatches = () => {
        void fetchMatches();
        void fetchRealMatches();
    };

    return (
        <div className="live-page">

            {/* MAIN HEADING */}
            <div className="live-heading">
                <div>
                    <p className="live-eyebrow">
                        KRIKBUZZ LIVE / CRICKET
                    </p>

                    <h1>Live Match Centre</h1>

                    <p>
                        Follow real cricket matches, scores and demo updates.
                    </p>

                    <span className="connection-status">
                        ● Demo Feed: {connectionStatus}
                    </span>
                </div>

                <button
                    onClick={refreshAllMatches}
                    className="refresh-button"
                >
                    ↻ Refresh
                </button>
            </div>

            {/* REAL CRICKET MATCHES */}
            <section className="real-matches-section">
                <div className="live-heading">
                    <div>
                        <p className="live-eyebrow">
                            CRICKETDATA API
                        </p>

                        <h2>🌍 Real Cricket Matches</h2>

                        <p>
                            International cricket and supported leagues.
                        </p>
                    </div>

                    <button
                        className="refresh-button"
                        onClick={() => void fetchRealMatches()}
                        disabled={realLoading}
                    >
                        {realLoading
                            ? "Loading..."
                            : "↻ Refresh Real Matches"}
                    </button>
                </div>

                {realLoading && (
                    <p className="live-message">
                        Loading real cricket matches...
                    </p>
                )}

                {realError && (
                    <div className="live-error">
                        {realError}
                    </div>
                )}

                {!realLoading &&
                    !realError &&
                    realMatches.length === 0 && (
                        <div className="empty-matches">
                            <span>🏏</span>
                            <h3>No real matches available</h3>
                            <p>
                                No match records were returned by the API.
                            </p>
                        </div>
                    )}

                {/* REAL MATCH DETAILS */}
                {!realLoading &&
                    !realError &&
                    selectedRealMatch && (
                        <div className="selected-match-details">
                            <button
                                className="refresh-button"
                                onClick={closeRealMatch}
                            >
                                ← Back to Real Matches
                            </button>

                            <div className="live-match-card">
                                <div className="live-card-header">
                                    <span>REAL CRICKET MATCH</span>

                                    <span className="match-other-status">
                                        {selectedRealMatch.status ||
                                            "Status unavailable"}
                                    </span>
                                </div>

                                <h2>
                                    {selectedRealMatch.name ||
                                        "Cricket Match"}
                                </h2>

                                <p>
                                    <strong>Match Type:</strong>{" "}
                                    {selectedRealMatch.matchType ||
                                        "Unavailable"}
                                </p>

                                <p>
                                    <strong>Venue:</strong>{" "}
                                    {selectedRealMatch.venue ||
                                        "Not announced"}
                                </p>

                                {Array.isArray(selectedRealMatch.score) &&
                                    selectedRealMatch.score.length > 0 && (
                                        <div className="ball-feed">
                                            <h3>Available Innings Scores</h3>

                                            {selectedRealMatch.score.map(
                                                (item, index) => (
                                                    <p key={index}>
                                                        <strong>
                                                            {item.inning ||
                                                                `Innings ${index + 1}`}:
                                                        </strong>{" "}
                                                        {item.r ?? 0}/
                                                        {item.w ?? 0}
                                                        {" "}({item.o ?? 0} overs)
                                                    </p>
                                                )
                                            )}
                                        </div>
                                    )}

                                <div className="live-card-footer">
                                    <span>
                                        Match ID:{" "}
                                        {selectedRealMatch.id || "Unavailable"}
                                    </span>

                                    <span>Real Cricket Data</span>
                                </div>

                                <p className="live-message">
                                    Match information is provided by the
                                    CricketData API.
                                </p>
                            </div>
                        </div>
                    )}

                {/* REAL MATCH LIST */}
                {!realLoading &&
                    !realError &&
                    !selectedRealMatch &&
                    realMatches.length > 0 && (
                        <div className="live-match-grid">
                            {realMatches.map((match, index) => (
                                <div
                                    className="live-match-card clickable-match-card"
                                    key={match.id || match.name || index}
                                    role="button"
                                    tabIndex={0}
                                    onClick={() => openRealMatch(match)}
                                    onKeyDown={(event) => {
                                        if (
                                            event.key === "Enter" ||
                                            event.key === " "
                                        ) {
                                            event.preventDefault();
                                            openRealMatch(match);
                                        }
                                    }}
                                    title="Click to view match details"
                                >
                                    <div className="live-card-header">
                                        <span>REAL CRICKET MATCH</span>

                                        <span className="match-other-status">
                                            {match.status ||
                                                "Status unavailable"}
                                        </span>
                                    </div>

                                    <h3>
                                        {match.name || "Cricket Match"}
                                    </h3>

                                    <p>
                                        <strong>Match Type:</strong>{" "}
                                        {match.matchType || "Unavailable"}
                                    </p>

                                    <p>
                                        <strong>Venue:</strong>{" "}
                                        {match.venue || "Not announced"}
                                    </p>

                                    <div className="live-card-footer">
                                        <span>CricketData</span>
                                        <span>View Details →</span>
                                    </div>
                                </div>
                            ))}
                        </div>
                    )}
            </section>

            {/* DEMO MATCHES */}
            <section className="demo-matches-section">
                <h2>🎮 Demo Matches</h2>

                <p>
                    Matches generated by your existing simulator.
                </p>

                {loading && (
                    <p className="live-message">
                        Loading demo matches...
                    </p>
                )}

                {error && (
                    <div className="live-error">
                        {error}

                        <button onClick={() => void fetchMatches()}>
                            Try Again
                        </button>
                    </div>
                )}

                {/* DEMO MATCH DETAILS */}
                {!loading &&
                    !error &&
                    selectedMatch && (
                        <div className="selected-match-details">
                            <button
                                className="refresh-button"
                                onClick={closeMatch}
                            >
                                ← Back to All Matches
                            </button>

                            <div className="live-match-card">
                                <div className="live-card-header">
                                    <span>DEMO CRICKET MATCH</span>

                                    <span
                                        className={
                                            String(selectedMatch.status).toUpperCase() ===
                                            "LIVE"
                                                ? "match-live-status"
                                                : "match-other-status"
                                        }
                                    >
                                        {selectedMatch.status}
                                    </span>
                                </div>

                                <h2>
                                    {getTeamA(selectedMatch)} vs{" "}
                                    {getTeamB(selectedMatch)}
                                </h2>

                                <div className="live-team">
                                    <strong>
                                        {getTeamA(selectedMatch)}
                                    </strong>

                                    <strong className="live-score">
                                        {getFirstInningsScore(selectedMatch) ??
                                            "Not yet started"}
                                    </strong>
                                </div>

                                <p className="live-message">
                                    First Innings · Overs:{" "}
                                    {getOvers(
                                        selectedMatch.firstInningsLegalBalls
                                    )}
                                </p>

                                <div className="live-team">
                                    <strong>
                                        {getTeamB(selectedMatch)}
                                    </strong>

                                    <strong className="live-score">
                                        {getSecondInningsLabel(selectedMatch)}
                                    </strong>
                                </div>

                                <p className="live-message">
                                    Second Innings · Overs:{" "}
                                    {getOvers(
                                        selectedMatch.secondInningsLegalBalls
                                    )}
                                </p>

                                <div className="live-card-footer">
                                    <span>
                                        Match ID: {selectedMatch.id}
                                    </span>

                                    <span>
                                        Current Innings:{" "}
                                        {selectedMatch.innings ?? 1}
                                    </span>
                                </div>

                                {String(selectedMatch.status).toUpperCase() ===
                                    "LIVE" && renderBallFeed(selectedMatch)}

                                {String(selectedMatch.status).toUpperCase() ===
                                    "COMPLETED" && (
                                        <div className="ball-feed">
                                            <h3>Match Completed</h3>

                                            <p>
                                                Final first-innings score:{" "}
                                                {getFirstInningsScore(selectedMatch) ??
                                                    "Unavailable"}
                                            </p>

                                            <p>
                                                Final second-innings score:{" "}
                                                {getSecondInningsScore(selectedMatch) ??
                                                    "Not recorded"}
                                            </p>

                                            {selectedMatch.result && (
                                                <p>
                                                    <strong>Match Result:</strong>{" "}
                                                    {selectedMatch.result}
                                                </p>
                                            )}

                                            {selectedMatch.winner && (
                                                <p>
                                                    <strong>Winner:</strong>{" "}
                                                    {selectedMatch.winner}
                                                </p>
                                            )}
                                        </div>
                                    )}
                            </div>
                        </div>
                    )}

                {/* EMPTY DEMO MATCH LIST */}
                {!loading &&
                    !error &&
                    !selectedMatch &&
                    matches.length === 0 && (
                        <div className="empty-matches">
                            <span>🏏</span>
                            <h3>No demo matches available</h3>
                            <p>
                                Start a demo match from Admin Dashboard.
                            </p>
                        </div>
                    )}

                {/* DEMO MATCH LIST */}
                {!loading &&
                    !error &&
                    !selectedMatch &&
                    matches.length > 0 && (
                        <div className="live-match-grid">
                            {matches.map((match) => (
                                <div
                                    className="live-match-card clickable-match-card"
                                    key={match.id}
                                    role="button"
                                    tabIndex={0}
                                    onClick={() => openMatch(match)}
                                    onKeyDown={(event) => {
                                        if (
                                            event.key === "Enter" ||
                                            event.key === " "
                                        ) {
                                            event.preventDefault();
                                            openMatch(match);
                                        }
                                    }}
                                    title="Click to view match details"
                                >
                                    <div className="live-card-header">
                                        <span>DEMO CRICKET MATCH</span>

                                        <span
                                            className={
                                                String(match.status).toUpperCase() ===
                                                "LIVE"
                                                    ? "match-live-status"
                                                    : "match-other-status"
                                            }
                                        >
                                            {match.status || "UPCOMING"}
                                        </span>
                                    </div>

                                    <div className="live-team">
                                        <div>
                                            <span className="live-team-icon">
                                                🏏
                                            </span>

                                            <strong>{getTeamA(match)}</strong>
                                        </div>

                                        <strong className="live-score">
                                            {getFirstInningsScore(match) ??
                                                "Not yet started"}
                                        </strong>
                                    </div>

                                    <div className="live-team">
                                        <div>
                                            <span className="live-team-icon">
                                                🏏
                                            </span>

                                            <strong>{getTeamB(match)}</strong>
                                        </div>

                                        <strong className="live-score">
                                            {getSecondInningsLabel(match)}
                                        </strong>
                                    </div>

                                    <div className="live-card-footer">
                                        <span>
                                            First innings:{" "}
                                            {getOvers(
                                                match.firstInningsLegalBalls
                                            )} overs
                                        </span>

                                        <span>
                                            Second innings:{" "}
                                            {getOvers(
                                                match.secondInningsLegalBalls
                                            )} overs
                                        </span>
                                    </div>

                                    <div className="live-card-footer">
                                        <span>Match ID: {match.id}</span>
                                        <span>View Details →</span>
                                    </div>

                                    {String(match.status).toUpperCase() ===
                                        "LIVE" && renderBallFeed(match)}
                                </div>
                            ))}
                        </div>
                    )}
            </section>
        </div>
    );
}

export default LiveMatches;