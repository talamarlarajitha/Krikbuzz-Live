import React, { useEffect, useState } from "react";
import { API_URL } from "./config";
import "./MatchSummary.css";

const API = `${API_URL}/api/matches`;

function MatchSummary() {
    const [matches, setMatches] = useState([]);
    const [selectedMatch, setSelectedMatch] = useState("");
    const [summary, setSummary] = useState(null);
    const [loadingMatches, setLoadingMatches] = useState(true);
    const [loadingSummary, setLoadingSummary] = useState(false);
    const [error, setError] = useState("");

    const token = localStorage.getItem("token");

    useEffect(() => {
        const loadMatches = async () => {
            try {
                setLoadingMatches(true);
                setError("");

                const response = await fetch(API, {
                    headers: {
                        Authorization: `Bearer ${token}`
                    }
                });

                if (!response.ok) {
                    throw new Error(
                        response.status === 401 || response.status === 403
                            ? "Your session may have expired. Please log in again."
                            : "Unable to load matches."
                    );
                }

                const data = await response.json();
                const matchList = Array.isArray(data) ? data : [];

                setMatches(matchList);

                if (matchList.length > 0) {
                    setSelectedMatch(String(matchList[0].id));
                } else {
                    setError("No matches are available yet.");
                }
            } catch (err) {
                setError(err.message || "Unable to connect to the backend.");
            } finally {
                setLoadingMatches(false);
            }
        };

        loadMatches();
    }, [token]);

    useEffect(() => {
        if (!selectedMatch) {
            setSummary(null);
            return;
        }

        const loadSummary = async () => {
            try {
                setLoadingSummary(true);
                setError("");
                setSummary(null);

                const response = await fetch(
                    `${API}/${selectedMatch}/summary`,
                    {
                        headers: {
                            Authorization: `Bearer ${token}`
                        }
                    }
                );

                if (!response.ok) {
                    throw new Error(
                        response.status === 401 || response.status === 403
                            ? "Access denied. Please log in again."
                            : "Unable to load the match summary."
                    );
                }

                const data = await response.json();
                setSummary(data);
            } catch (err) {
                setError(err.message || "Unable to load match summary.");
            } finally {
                setLoadingSummary(false);
            }
        };

        loadSummary();
    }, [selectedMatch, token]);

    if (loadingMatches) {
        return <div className="summary-message">Loading matches...</div>;
    }

    return (
        <section className="match-summary-page">
            <div className="summary-heading">
                <div>
                    <p className="summary-eyebrow">AI POWERED INSIGHTS</p>
                    <h1>Match Summary</h1>
                    <p>
                        Understand match performance through recorded
                        ball-by-ball data.
                    </p>
                </div>
            </div>

            <div className="summary-selector">
                <label htmlFor="summary-match">Select Match</label>
                <select
                    id="summary-match"
                    value={selectedMatch}
                    onChange={(event) => setSelectedMatch(event.target.value)}
                >
                    {matches.map((match) => (
                        <option key={match.id} value={match.id}>
                            {match.teamA} vs {match.teamB} — Match #{match.id}
                        </option>
                    ))}
                </select>
            </div>

            {error && (
                <div className="summary-error" role="alert">
                    {error}
                </div>
            )}

            {loadingSummary && (
                <div className="summary-message">
                    Calculating match insights...
                </div>
            )}

            {summary && !loadingSummary && (
                <>
                    <div className="summary-score-card">
                        <p>{summary.status || "Match information"}</p>
                        <h2>
                            {summary.teamA} <span>vs</span> {summary.teamB}
                        </h2>
                        <div className="summary-total">
                            {summary.totalRuns}/{summary.totalWickets}
                        </div>
                        <p>Total recorded runs and wickets</p>
                    </div>

                    <div className="summary-section">
                        <h2>Match Overview</h2>
                        <p>{summary.summary}</p>
                    </div>

                    <div className="summary-section">
                        <h2>Innings Performance</h2>

                        {summary.innings?.length > 0 ? (
                            <div className="summary-grid">
                                {summary.innings.map((innings) => (
                                    <div
                                        className="summary-stat-card"
                                        key={innings.innings}
                                    >
                                        <h3>Innings {innings.innings}</h3>
                                        <strong>
                                            {innings.runs}/{innings.wickets}
                                        </strong>
                                        <p>
                                            Overs: {innings.completedOvers}.
                                            {innings.remainingBalls}
                                        </p>
                                        <p>
                                            Run Rate: {innings.runRate}
                                        </p>
                                    </div>
                                ))}
                            </div>
                        ) : (
                            <p>No innings data available.</p>
                        )}
                    </div>

                    <div className="summary-section">
                        <h2>Batting Performance</h2>
                        {summary.batting?.length > 0 ? (
                            <div className="summary-table-wrap">
                                <table className="summary-table">
                                    <thead>
                                    <tr>
                                        <th>Innings</th>
                                        <th>Batter</th>
                                        <th>Runs</th>
                                        <th>Deliveries</th>
                                        <th>4s</th>
                                        <th>6s</th>
                                    </tr>
                                    </thead>
                                    <tbody>
                                    {summary.batting.map((player, index) => (
                                        <tr key={`${player.player}-${index}`}>
                                            <td>{player.innings}</td>
                                            <td>{player.player}</td>
                                            <td>{player.runs}</td>
                                            <td>{player.deliveriesRecorded}</td>
                                            <td>{player.fours}</td>
                                            <td>{player.sixes}</td>
                                        </tr>
                                    ))}
                                    </tbody>
                                </table>
                            </div>
                        ) : (
                            <p>No batting records available.</p>
                        )}
                    </div>

                    <div className="summary-section">
                        <h2>Bowling Performance</h2>
                        {summary.bowling?.length > 0 ? (
                            <div className="summary-table-wrap">
                                <table className="summary-table">
                                    <thead>
                                    <tr>
                                        <th>Innings</th>
                                        <th>Bowler</th>
                                        <th>Runs Conceded</th>
                                        <th>Legal Overs</th>
                                        <th>Wickets Observed</th>
                                    </tr>
                                    </thead>
                                    <tbody>
                                    {summary.bowling.map((player, index) => (
                                        <tr key={`${player.player}-${index}`}>
                                            <td>{player.innings}</td>
                                            <td>{player.player}</td>
                                            <td>{player.runsConceded}</td>
                                            <td>{player.legalOvers}</td>
                                            <td>{player.wicketsObserved}</td>
                                        </tr>
                                    ))}
                                    </tbody>
                                </table>
                            </div>
                        ) : (
                            <p>No bowling records available.</p>
                        )}
                    </div>

                    <div className="summary-section">
                        <h2>Match Highlights</h2>
                        {summary.highlights?.length > 0 ? (
                            <ul className="summary-list">
                                {summary.highlights.map((item, index) => (
                                    <li key={index}>{item}</li>
                                ))}
                            </ul>
                        ) : (
                            <p>No highlights available.</p>
                        )}
                    </div>

                    <div className="summary-section">
                        <h2>Turning Points</h2>
                        {summary.turningPoints?.length > 0 ? (
                            <ul className="summary-list turning-points">
                                {summary.turningPoints.map((item, index) => (
                                    <li key={index}>{item}</li>
                                ))}
                            </ul>
                        ) : (
                            <p>No turning points recorded.</p>
                        )}
                    </div>

                    <p className="summary-note">
                        Insights are calculated from stored ball-by-ball
                        records. They are not independently verified match
                        statistics.
                    </p>
                </>
            )}
        </section>
    );
}

export default MatchSummary;