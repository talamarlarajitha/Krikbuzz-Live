import React, { useEffect, useState } from "react";
import { API_URL } from "./config";
import "./FanDashboard.css";

function FanDashboard() {
    const [dashboard, setDashboard] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    const loadDashboard = async () => {
        try {
            setLoading(true);
            setError("");

            const token = localStorage.getItem("token");

            const response = await fetch(
                `${API_URL}/api/fan/dashboard`,
                {
                    method: "GET",
                    headers: {
                        "Content-Type": "application/json",
                        Authorization: `Bearer ${token}`
                    }
                }
            );

            if (!response.ok) {
                throw new Error(
                    response.status === 401
                        ? "Please log in again."
                        : "Unable to load your dashboard."
                );
            }

            const data = await response.json();
            setDashboard(data);

        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        loadDashboard();
    }, []);

    if (loading) {
        return <div className="fan-dashboard"><p>Loading your dashboard...</p></div>;
    }

    if (error) {
        return (
            <div className="fan-dashboard">
                <h2>Personal Fan Dashboard</h2>
                <p className="fan-error">{error}</p>
                <button onClick={loadDashboard}>Try Again</button>
            </div>
        );
    }

    if (!dashboard) return null;

    return (
        <div className="fan-dashboard">
            <div className="fan-dashboard-header">
                <div>
                    <p className="fan-eyebrow">YOUR CRICKET JOURNEY</p>
                    <h1>Welcome, {dashboard.name}!</h1>
                    <p>Track your prediction performance and achievements.</p>
                </div>
                <button onClick={loadDashboard}>Refresh</button>
            </div>

            <div className="fan-stat-grid">
                <div className="fan-stat-card">
                    <span>Total Points</span>
                    <strong>{dashboard.totalPoints}</strong>
                </div>

                <div className="fan-stat-card">
                    <span>Global Rank</span>
                    <strong>{dashboard.rank > 0 ? `#${dashboard.rank}` : "—"}</strong>
                </div>

                <div className="fan-stat-card">
                    <span>Accuracy</span>
                    <strong>{dashboard.accuracy}%</strong>
                </div>

                <div className="fan-stat-card">
                    <span>Predictions</span>
                    <strong>{dashboard.totalPredictions}</strong>
                </div>
            </div>

            <section className="fan-section">
                <h2>Prediction Performance</h2>

                <div className="fan-performance-grid">
                    <div>
                        <strong>{dashboard.settledPredictions}</strong>
                        <span>Settled</span>
                    </div>
                    <div>
                        <strong>{dashboard.exactPredictions}</strong>
                        <span>Exact predictions</span>
                    </div>
                    <div>
                        <strong>{dashboard.adjacentPredictions}</strong>
                        <span>Partially correct</span>
                    </div>
                    <div>
                        <strong>{dashboard.incorrectPredictions}</strong>
                        <span>Incorrect</span>
                    </div>
                </div>

                <div className="fan-progress">
                    <div
                        className="fan-progress-fill"
                        style={{ width: `${Math.min(dashboard.accuracy, 100)}%` }}
                    />
                </div>
                <small>
                    Exact prediction accuracy: {dashboard.accuracy}%
                    {" · "}Calculated from settled predictions only (pending and voided overs excluded).
                </small>
            </section>

            <section className="fan-section">
                <h2>Achievements & Badges</h2>

                {dashboard.achievements.length > 0 ? (
                    <div className="fan-badge-list">
                        {dashboard.achievements.map((achievement, index) => (
                            <div className="fan-badge" key={index}>
                                🏆 {achievement}
                            </div>
                        ))}
                    </div>
                ) : (
                    <p className="fan-empty">
                        No badges earned yet. Keep making predictions to unlock achievements!
                    </p>
                )}
            </section>
        </div>
    );
}

export default FanDashboard;