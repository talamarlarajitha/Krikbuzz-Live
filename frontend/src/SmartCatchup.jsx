import React, { useCallback, useEffect, useState } from "react";
import { API_URL } from "./config";
import "./SmartCatchup.css";

function SmartCatchup() {
    const [matches, setMatches] = useState([]);
    const [matchId, setMatchId] = useState("");
    const [balls, setBalls] = useState([]);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");
    const [lastUpdated, setLastUpdated] = useState(null);

    const token = localStorage.getItem("token");

    const loadMatches = useCallback(async () => {
        try {
            const response = await fetch(`${API_URL}/api/matches`, {
                headers: { Authorization: `Bearer ${token}` }
            });

            if (!response.ok) throw new Error("Unable to load matches.");

            const data = await response.json();
            setMatches(data);

            if (data.length > 0) {
                setMatchId(current => current || String(data[0].id));
            }
        } catch (err) {
            setError(err.message);
        }
    }, [token]);

    const loadBalls = useCallback(async (showLoading = true) => {
        if (!matchId) return;

        if (showLoading) {
            setLoading(true);
        }
        setError("");

        try {
            const response = await fetch(
                `${API_URL}/api/matches/${matchId}/balls`,
                {
                    headers: { Authorization: `Bearer ${token}` }
                }
            );

            if (!response.ok) {
                throw new Error("Unable to load ball history.");
            }

            const data = await response.json();
            setBalls(data.balls || []);
            setLastUpdated(new Date());
        } catch (err) {
            setError(err.message);
        } finally {
            if (showLoading) {
                setLoading(false);
            }
        }
    }, [matchId, token]);

    useEffect(() => {
        loadMatches();
    }, [loadMatches]);

    useEffect(() => {
        if (!matchId) return;

        loadBalls(true);

        const interval = setInterval(() => loadBalls(false), 3000);

        return () => clearInterval(interval);
    }, [matchId, loadBalls]);

    const totalRuns = balls.reduce(
        (sum, ball) => sum + (ball.totalRuns || 0), 0
    );

    const wickets = balls.filter(ball => ball.wicket).length;
    const legalBalls = balls.filter(ball => ball.legalBall).length;
    const overs = `${Math.floor(legalBalls / 6)}.${legalBalls % 6}`;

    const highlights = balls.filter(
        ball => ball.wicket || ball.runsOffBat >= 4
    );

    const fours = balls.filter(ball => ball.runsOffBat === 4).length;
    const sixes = balls.filter(ball => ball.runsOffBat === 6).length;

    const inningsCount = new Set(balls.map(ball => ball.innings)).size;

    const summary = balls.length === 0
        ? "No deliveries recorded yet. The summary will appear as the match progresses."
        : `Across ${inningsCount} recorded innings, the match has ${totalRuns} runs and ${wickets} wickets in ${overs} overs, including ${fours} four(s) and ${sixes} six(es) across ${balls.length} recorded deliveries.`;

    return (
        <div className="catchup-page">
            <div className="catchup-header">
                <div>
                    <p className="catchup-eyebrow">KRIKBUZZ LIVE / MATCH CENTRE</p>
                    <h1>Smart Match Catch-up</h1>
                    <p>Stay updated with every delivery and important moment.</p>
                </div>

                <button
                    className="catchup-refresh"
                    onClick={() => loadBalls(true)}
                    disabled={loading}
                >
                    {loading ? "Loading..." : "↻ Refresh"}
                </button>
            </div>

            <div className="catchup-selector">
                <label htmlFor="catchup-match">Select Match</label>
                <select
                    id="catchup-match"
                    value={matchId}
                    onChange={e => setMatchId(e.target.value)}
                >
                    {matches.map(match => (
                        <option key={match.id} value={match.id}>
                            {match.teamA} vs {match.teamB}
                        </option>
                    ))}
                </select>
            </div>

            {lastUpdated && (
                <p className="catchup-message">
                    Last updated: {lastUpdated.toLocaleTimeString()}
                    {" · "}Auto-refresh every 3 seconds
                </p>
            )}

            {error && <div className="catchup-error">{error}</div>}

            <div className="catchup-stats">
                <div className="catchup-stat">
                    <span>Total Runs</span>
                    <strong>{totalRuns}</strong>
                </div>
                <div className="catchup-stat">
                    <span>Wickets</span>
                    <strong>{wickets}</strong>
                </div>
                <div className="catchup-stat">
                    <span>Overs</span>
                    <strong>{overs}</strong>
                </div>
                <div className="catchup-stat">
                    <span>Deliveries</span>
                    <strong>{balls.length}</strong>
                </div>
            </div>

            <section className="catchup-section">
                <h2>Match Catch-up Summary</h2>
                <p>{summary}</p>
                <small>Statistics-based summary from recorded match data.</small>
            </section>

            <section className="catchup-section">
                <h2>Important Moments</h2>

                {highlights.length === 0 ? (
                    <p className="catchup-message">No major moments yet.</p>
                ) : (
                    highlights.slice().reverse().map(ball => (
                        <div className="catchup-highlight" key={ball.seq}>
                            <strong>
                                {ball.wicket
                                    ? "🏏 WICKET"
                                    : `🔥 ${ball.totalRuns} RUNS`}
                            </strong>
                            <span>
                                Innings {ball.innings} · Over {ball.overNumber}, delivery {ball.deliveryNumber}
                            </span>
                            <p>{ball.commentary || "Commentary unavailable."}</p>
                        </div>
                    ))
                )}
            </section>

            <section className="catchup-section">
                <h2>Ball-by-Ball History</h2>

                {balls.length === 0 ? (
                    <p className="catchup-message">No ball records available.</p>
                ) : (
                    <div className="catchup-ball-list">
                        {balls.slice().reverse().map(ball => (
                            <div className="catchup-ball" key={ball.seq}>
                                <div>
                                    <strong>
                                        Inn {ball.innings} · {ball.overNumber}.{ball.deliveryNumber}
                                    </strong>
                                    <span>Ball #{ball.seq}</span>
                                </div>

                                <strong className={ball.wicket ? "wicket-text" : ""}>
                                    {ball.wicket
                                        ? "WICKET"
                                        : `${ball.totalRuns} RUN${ball.totalRuns === 1 ? "" : "S"}`}
                                </strong>

                                <span>
                                    {ball.extraType ||
                                        (ball.legalBall ? "Legal" : "Extra")}
                                </span>

                                <p className="ball-commentary">
                                    🎙️ {ball.commentary || "Commentary unavailable."}
                                </p>
                            </div>
                        ))}
                    </div>
                )}
            </section>
        </div>
    );
}

export default SmartCatchup;