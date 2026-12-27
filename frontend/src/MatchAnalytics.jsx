import React, { useEffect, useMemo, useState } from "react";
import { API_URL } from "./config";
import "./MatchAnalytics.css";

function MatchAnalytics() {
    const [matches, setMatches] = useState([]);
    const [matchId, setMatchId] = useState("");
    const [balls, setBalls] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [innings, setInnings] = useState("1");

    useEffect(() => {
        async function loadMatches() {
            try {
                const token = localStorage.getItem("token");
                const response = await fetch(`${API_URL}/api/matches`, {
                    headers: { Authorization: `Bearer ${token}` }
                });

                if (!response.ok) throw new Error("Unable to load matches.");

                const data = await response.json();
                const list = Array.isArray(data) ? data : data.matches || [];

                setMatches(list);
                if (list.length) setMatchId(String(list[0].id));
                else setLoading(false);
            } catch (err) {
                setError(err.message);
                setLoading(false);
            }
        }

        loadMatches();
    }, []);

    useEffect(() => {
        if (!matchId) return;

        async function loadBalls() {
            setLoading(true);
            setError("");
            setBalls([]);

            try {
                const token = localStorage.getItem("token");
                const response = await fetch(
                    `${API_URL}/api/matches/${matchId}/balls?since=0`,
                    { headers: { Authorization: `Bearer ${token}` } }
                );

                if (!response.ok) throw new Error("Unable to load ball records.");

                const data = await response.json();
                setBalls(Array.isArray(data) ? data : data.balls || []);
            } catch (err) {
                setError(err.message);
            } finally {
                setLoading(false);
            }
        }

        loadBalls();
    }, [matchId]);

    const inningsOptions = useMemo(
        () => [...new Set(
            balls.map(ball => Number(ball.innings)).filter(Number.isFinite)
        )].sort((a, b) => a - b),
        [balls]
    );

    useEffect(() => {
        if (
            inningsOptions.length > 0 &&
            !inningsOptions.includes(Number(innings))
        ) {
            setInnings(String(inningsOptions[0]));
        }
    }, [inningsOptions, innings]);

    const sortedBalls = useMemo(
        () => [...balls].sort((a, b) => Number(a.seq) - Number(b.seq)),
        [balls]
    );

    const selectedBalls = useMemo(
        () => sortedBalls.filter(
            ball => Number(ball.innings) === Number(innings)
        ),
        [sortedBalls, innings]
    );

    const inningsComparison = useMemo(() => {
        return inningsOptions.map(inningsNumber => {
            const inningsBalls = sortedBalls.filter(
                ball => Number(ball.innings) === inningsNumber
            );

            const runs = inningsBalls.reduce(
                (sum, ball) => sum + Number(ball.totalRuns || 0),
                0
            );

            const wickets = inningsBalls.filter(ball => ball.wicket).length;

            const legalBalls = inningsBalls.filter(
                ball => ball.legalBall
            ).length;

            const runRate = legalBalls > 0
                ? (runs / (legalBalls / 6)).toFixed(2)
                : "0.00";

            return {
                innings: inningsNumber,
                runs,
                wickets,
                legalBalls,
                overs: `${Math.floor(legalBalls / 6)}.${legalBalls % 6}`,
                runRate
            };
        });
    }, [sortedBalls, inningsOptions]);

    const analytics = useMemo(() => {
        let totalRuns = 0;
        let wickets = 0;
        let legalBalls = 0;

        const overs = new Map();
        const timeline = [];
        const wicketEvents = [];

        selectedBalls.forEach(ball => {
            const runs = Number(ball.totalRuns || 0);
            totalRuns += runs;

            const overNumber = Number(ball.overNumber || 0);

            if (!overs.has(overNumber)) {
                overs.set(overNumber, {
                    over: overNumber,
                    runs: 0,
                    wickets: 0,
                    legalBalls: 0
                });
            }

            const over = overs.get(overNumber);
            over.runs += runs;

            if (ball.legalBall) {
                legalBalls++;
                over.legalBalls++;
            }

            if (ball.wicket) {
                wickets++;

                wicketEvents.push({
                    seq: ball.seq,
                    over: overNumber,
                    runs: totalRuns,
                    wickets,
                    batsman: ball.batsman || "Batter",
                    bowler: ball.bowler || "Not recorded",
                    wicketType: ball.wicketType || "Not recorded",
                    overRuns: over.runs
                });

                over.wickets++;
            }

            timeline.push({
                seq: ball.seq,
                runs: totalRuns,
                wickets,
                over: overNumber
            });
        });

        const completedOvers = Math.floor(legalBalls / 6);
        const remainingBalls = legalBalls % 6;

        const runRate = legalBalls > 0
            ? (totalRuns / (legalBalls / 6)).toFixed(2)
            : "0.00";

        const overList = [...overs.values()].sort(
            (a, b) => a.over - b.over
        );

        const recentOvers = overList.slice(-5).reverse();

        const highScoringOvers = overList
            .filter(over => over.runs >= 12)
            .map(over => ({
                title: `High-scoring over ${over.over}`,
                detail: `${over.runs} runs came from the recorded deliveries in this over.`
            }));

        const wicketTurningPoints = wicketEvents.map(event => ({
            title: `Wicket in over ${event.over}`,
            detail: `${event.batsman} dismissed. Score: ${event.runs} runs and ${event.wickets} wickets.`
        }));

        const turningPoints = [
            ...highScoringOvers,
            ...wicketTurningPoints
        ].slice(-10).reverse();

        return {
            totalRuns,
            wickets,
            legalBalls,
            oversText: `${completedOvers}.${remainingBalls}`,
            runRate,
            overList,
            recentOvers,
            timeline,
            wicketEvents,
            turningPoints
        };
    }, [selectedBalls]);

    const maxRuns = Math.max(
        10,
        ...analytics.timeline.map(item => item.runs)
    );

    const chartWidth = 720;
    const chartHeight = 240;

    const points = analytics.timeline.map((item, index) => {
        const x = analytics.timeline.length <= 1
            ? 360
            : (index / (analytics.timeline.length - 1)) * chartWidth;

        const y = chartHeight -
            (item.runs / maxRuns) * (chartHeight - 20);

        return `${x},${y}`;
    }).join(" ");

    const currentMatch = matches.find(
        match => String(match.id) === matchId
    );

    const teamA = currentMatch?.teamA || currentMatch?.team1 || "Team A";
    const teamB = currentMatch?.teamB || currentMatch?.team2 || "Team B";

    return (
        <div className="analytics-page">
            <div className="analytics-header">
                <div>
                    <p className="analytics-eyebrow">KRIKBUZZ LIVE / INSIGHTS</p>
                    <h1>Match Momentum Analytics</h1>
                    <p>
                        Understand scoring trends and key match moments
                        from recorded deliveries.
                    </p>
                </div>

                <select
                    value={matchId}
                    onChange={e => setMatchId(e.target.value)}
                    aria-label="Select match"
                >
                    {matches.map(match => (
                        <option key={match.id} value={match.id}>
                            {match.teamA || match.team1 || "Team A"} vs{" "}
                            {match.teamB || match.team2 || "Team B"}
                            {" — Match #"}{match.id}
                        </option>
                    ))}
                </select>
            </div>

            {loading && (
                <p className="analytics-message">
                    Loading match analytics...
                </p>
            )}

            {error && (
                <p className="analytics-error">{error}</p>
            )}

            {!loading && !error && matches.length === 0 && (
                <p className="analytics-message">
                    No matches are available yet.
                </p>
            )}

            {!loading && !error && matchId && (
                <>
                    <div className="analytics-match-info">
                        <strong>{teamA} vs {teamB}</strong>
                        <span>{currentMatch?.status || "Match data"}</span>
                    </div>

                    <section className="analytics-card">
                        <h2>Innings Comparison</h2>
                        <p>
                            Comparison calculated from recorded deliveries
                            in each innings.
                        </p>

                        {inningsComparison.length === 0 ? (
                            <p>No innings records available.</p>
                        ) : (
                            inningsComparison.map((item, index) => (
                                <div className="analytics-row" key={item.innings}>
                                    <strong>
                                        {item.innings === 1
                                            ? teamA
                                            : item.innings === 2
                                                ? teamB
                                                : `Innings ${item.innings}`}
                                    </strong>
                                    <span>
                                        {item.runs}/{item.wickets}
                                    </span>
                                    <span>{item.overs} overs</span>
                                    <span>RR {item.runRate}</span>
                                </div>
                            ))
                        )}

                        {inningsComparison.length === 1 && (
                            <p>
                                Second innings comparison will appear
                                when its deliveries are recorded.
                            </p>
                        )}
                    </section>

                    <div className="innings-selector">
                        <label htmlFor="innings-select">
                            Select innings
                        </label>

                        <select
                            id="innings-select"
                            value={innings}
                            onChange={e => setInnings(e.target.value)}
                        >
                            {inningsOptions.map(value => (
                                <option key={value} value={value}>
                                    Innings {value}
                                </option>
                            ))}
                        </select>
                    </div>

                    {selectedBalls.length === 0 ? (
                        <div className="analytics-empty">
                            <h2>No ball data available</h2>
                            <p>
                                Analytics will appear when deliveries
                                are recorded for this innings.
                            </p>
                        </div>
                    ) : (
                        <>
                            <div className="analytics-stats">
                                <div className="analytics-stat">
                                    <span>Total Runs</span>
                                    <strong>{analytics.totalRuns}</strong>
                                </div>

                                <div className="analytics-stat">
                                    <span>Wickets</span>
                                    <strong>{analytics.wickets}</strong>
                                </div>

                                <div className="analytics-stat">
                                    <span>Overs</span>
                                    <strong>{analytics.oversText}</strong>
                                </div>

                                <div className="analytics-stat">
                                    <span>Run Rate</span>
                                    <strong>{analytics.runRate}</strong>
                                </div>
                            </div>

                            <section className="analytics-card">
                                <h2>Scoring Momentum</h2>
                                <p>
                                    Cumulative runs after each recorded delivery.
                                </p>

                                <div className="momentum-chart">
                                    <svg
                                        viewBox="0 0 720 260"
                                        role="img"
                                        aria-label="Cumulative runs momentum line chart"
                                    >
                                        {[0, 1, 2, 3, 4].map(line => {
                                            const y = 20 + line * 55;

                                            return (
                                                <line
                                                    key={line}
                                                    x1="0"
                                                    y1={y}
                                                    x2="720"
                                                    y2={y}
                                                    stroke="#263449"
                                                    strokeDasharray="5 5"
                                                />
                                            );
                                        })}

                                        {analytics.timeline.length > 1 && (
                                            <polyline
                                                points={points}
                                                fill="none"
                                                stroke="#38bdf8"
                                                strokeWidth="4"
                                                strokeLinejoin="round"
                                                strokeLinecap="round"
                                            />
                                        )}

                                        {analytics.timeline.map((item, index) => {
                                            const x = analytics.timeline.length <= 1
                                                ? 360
                                                : (index / (analytics.timeline.length - 1)) * chartWidth;

                                            const y = chartHeight -
                                                (item.runs / maxRuns) * (chartHeight - 20);

                                            return (
                                                <circle
                                                    key={item.seq}
                                                    cx={x}
                                                    cy={y}
                                                    r="3"
                                                    fill="#38bdf8"
                                                />
                                            );
                                        })}
                                    </svg>
                                </div>

                                <div className="chart-caption">
                                    <span>First delivery</span>
                                    <strong>{analytics.totalRuns} runs</strong>
                                    <span>Latest delivery</span>
                                </div>
                            </section>

                            <section className="analytics-card">
                                <h2>Over-by-Over Run Rate</h2>
                                <p>Runs scored in each recorded over.</p>

                                <div className="over-chart">
                                    {analytics.overList.map(over => {
                                        const highestOverRuns = Math.max(
                                            1,
                                            ...analytics.overList.map(
                                                item => item.runs
                                            )
                                        );

                                        return (
                                            <div
                                                className="over-column"
                                                key={over.over}
                                            >
                                                <strong>{over.runs}</strong>

                                                <div className="over-bar-area">
                                                    <div
                                                        className="over-bar"
                                                        style={{
                                                            height: `${Math.max(
                                                                5,
                                                                over.runs / highestOverRuns * 100
                                                            )}%`
                                                        }}
                                                    />
                                                </div>

                                                <span>Over {over.over}</span>

                                                {over.wickets > 0 && (
                                                    <small>
                                                        {over.wickets} W
                                                    </small>
                                                )}
                                            </div>
                                        );
                                    })}
                                </div>
                            </section>

                            <div className="analytics-two-column">
                                <section className="analytics-card">
                                    <h2>Recent Overs</h2>

                                    {analytics.recentOvers.map(over => (
                                        <div
                                            className="analytics-row"
                                            key={over.over}
                                        >
                                            <span>Over {over.over}</span>
                                            <strong>{over.runs} runs</strong>
                                            <span>{over.wickets} wickets</span>
                                        </div>
                                    ))}
                                </section>

                                <section className="analytics-card">
                                    <h2>Wicket Impact</h2>

                                    {analytics.wicketEvents.length === 0 ? (
                                        <p>
                                            No wickets recorded in this innings.
                                        </p>
                                    ) : (
                                        analytics.wicketEvents
                                            .slice()
                                            .reverse()
                                            .map(event => (
                                                <div
                                                    className="analytics-row"
                                                    key={event.seq}
                                                >
                                                    <span>Over {event.over}</span>
                                                    <strong>{event.batsman}</strong>
                                                    <span>
                                                        {event.runs} runs,
                                                        {` ${event.wickets} W`}
                                                    </span>
                                                    <span>
                                                        {event.wicketType}
                                                    </span>
                                                    <span>
                                                        Bowler: {event.bowler}
                                                    </span>
                                                </div>
                                            ))
                                    )}
                                </section>
                            </div>

                            <section className="analytics-card">
                                <h2>Turning Points</h2>

                                {analytics.turningPoints.length === 0 ? (
                                    <p>
                                        No major turning points identified
                                        in the recorded data yet.
                                    </p>
                                ) : (
                                    analytics.turningPoints.map((event, index) => (
                                        <div
                                            className="turning-point"
                                            key={`${event.title}-${index}`}
                                        >
                                            <strong>{event.title}</strong>
                                            <p>{event.detail}</p>
                                        </div>
                                    ))
                                )}
                            </section>
                        </>
                    )}
                </>
            )}
        </div>
    );
}

export default MatchAnalytics;