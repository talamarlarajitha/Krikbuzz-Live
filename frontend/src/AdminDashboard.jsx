import React, { useEffect, useState } from "react";
import { API_URL } from "./config";

function AdminDashboard() {
    const [matchId, setMatchId] = useState("");

    const [matchCode, setMatchCode] = useState("");
    const [teamA, setTeamA] = useState("");
    const [teamB, setTeamB] = useState("");

    const [status, setStatus] = useState(null);
    const [loading, setLoading] = useState(false);
    const [creating, setCreating] = useState(false);

    const [message, setMessage] = useState("");
    const [error, setError] = useState("");

    const API = `${API_URL}/api/admin/simulator`;
    const MATCH_API = `${API_URL}/api/matches`;

    const getHeaders = () => ({
        Authorization: `Bearer ${localStorage.getItem("token")}`
    });

    const readResponse = async (response) => {
        const text = await response.text();

        if (!text) return {};

        try {
            return JSON.parse(text);
        } catch {
            return { message: text };
        }
    };

    const loadStatus = async () => {
        try {
            const response = await fetch(`${API}/status`, {
                headers: getHeaders()
            });

            const data = await readResponse(response);

            if (!response.ok) {
                throw new Error(
                    response.status === 403
                        ? "Access denied. ADMIN permission required."
                        : data.message || "Unable to load simulator status."
                );
            }

            setStatus(data);
        } catch (err) {
            setError(err.message);
        }
    };

    useEffect(() => {
        loadStatus();
    }, []);

    // Create a new LIVE demo match
    const handleCreateMatch = async (e) => {
        e.preventDefault();

        if (!matchCode.trim() || !teamA.trim() || !teamB.trim()) {
            setError("Please fill in all match details.");
            return;
        }

        if (teamA.trim().toLowerCase() === teamB.trim().toLowerCase()) {
            setError("Team A and Team B must be different.");
            return;
        }

        setCreating(true);
        setMessage("");
        setError("");

        try {
            const response = await fetch(`${MATCH_API}/admin/demo`, {
                method: "POST",
                headers: {
                    ...getHeaders(),
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    matchCode: matchCode.trim(),
                    teamA: teamA.trim(),
                    teamB: teamB.trim()
                })
            });

            const data = await readResponse(response);

            if (!response.ok) {
                throw new Error(
                    data.message ||
                    data.detail ||
                    "Unable to create demo match."
                );
            }

            if (!data.id) {
                throw new Error(
                    "Match was created, but the response did not contain a match ID."
                );
            }

            setMatchId(String(data.id));

            setMessage(
                `LIVE demo match created successfully! Match ID: ${data.id}`
            );

            setMatchCode("");
            setTeamA("");
            setTeamB("");

            await loadStatus();

        } catch (err) {
            setError(err.message);
        } finally {
            setCreating(false);
        }
    };

    // Start or stop the match simulator
    const handleSimulator = async (action) => {
        if (!matchId || Number(matchId) <= 0) {
            setError("Please enter a valid match ID.");
            return;
        }

        setLoading(true);
        setMessage("");
        setError("");

        try {
            const response = await fetch(
                `${API}/${matchId}/${action}`,
                {
                    method: "POST",
                    headers: getHeaders()
                }
            );

            const data = await readResponse(response);

            if (!response.ok) {
                throw new Error(
                    data.message ||
                    data.detail ||
                    "Simulator operation failed."
                );
            }

            setMessage(data.message || "Operation successful.");

            await loadStatus();

        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    };

    const cardStyle = {
        background: "#ffffff",
        padding: "22px",
        borderRadius: "12px",
        marginTop: "20px",
        boxShadow: "0 2px 10px rgba(0,0,0,0.08)"
    };

    const inputStyle = {
        display: "block",
        padding: "12px",
        width: "100%",
        maxWidth: "350px",
        border: "1px solid #ccc",
        borderRadius: "6px",
        marginTop: "7px",
        marginBottom: "15px",
        boxSizing: "border-box"
    };

    const buttonStyle = {
        padding: "12px 20px",
        color: "white",
        border: "none",
        borderRadius: "6px",
        cursor: "pointer"
    };

    return (
        <div style={{
            padding: "25px",
            maxWidth: "800px"
        }}>
            <h2>Admin Dashboard</h2>

            <p>
                Create live demo matches and manage match simulation.
            </p>

            {/* Create LIVE Demo Match */}
            <div style={cardStyle}>
                <h3>Create LIVE Demo Match</h3>

                <p>
                    Create a new match before starting the simulator.
                </p>

                <form onSubmit={handleCreateMatch}>
                    <label htmlFor="matchCode">
                        Match Code
                    </label>

                    <input
                        id="matchCode"
                        type="text"
                        value={matchCode}
                        onChange={(e) => setMatchCode(e.target.value)}
                        placeholder="Example: DEMO2026"
                        style={inputStyle}
                        required
                    />

                    <label htmlFor="teamA">
                        Team A
                    </label>

                    <input
                        id="teamA"
                        type="text"
                        value={teamA}
                        onChange={(e) => setTeamA(e.target.value)}
                        placeholder="Example: India"
                        style={inputStyle}
                        required
                    />

                    <label htmlFor="teamB">
                        Team B
                    </label>

                    <input
                        id="teamB"
                        type="text"
                        value={teamB}
                        onChange={(e) => setTeamB(e.target.value)}
                        placeholder="Example: Australia"
                        style={inputStyle}
                        required
                    />

                    <button
                        type="submit"
                        disabled={creating}
                        style={{
                            ...buttonStyle,
                            background: creating ? "#64748b" : "#2563eb"
                        }}
                    >
                        {creating ? "Creating Match..." : "Create LIVE Match"}
                    </button>
                </form>
            </div>

            {/* Match Simulator Control */}
            <div style={cardStyle}>
                <h3>Match Simulator Control</h3>

                <p>
                    <strong>Simulator status: </strong>
                    {status === null
                        ? "Checking..."
                        : status.running
                            ? "Running"
                            : "Stopped"}
                </p>

                {status?.running && (
                    <p>
                        <strong>Active Match ID:</strong>{" "}
                        {status.matchId}
                    </p>
                )}

                <label
                    htmlFor="matchId"
                    style={{ display: "block", marginBottom: "8px" }}
                >
                    Match ID
                </label>

                <input
                    id="matchId"
                    type="number"
                    min="1"
                    value={matchId}
                    onChange={(e) => setMatchId(e.target.value)}
                    placeholder="Enter match ID"
                    style={inputStyle}
                />

                <div style={{
                    display: "flex",
                    gap: "12px",
                    flexWrap: "wrap"
                }}>
                    <button
                        onClick={() => handleSimulator("start")}
                        disabled={loading || creating}
                        style={{
                            ...buttonStyle,
                            background: "#16803c"
                        }}
                    >
                        {loading ? "Please wait..." : "Start Simulator"}
                    </button>

                    <button
                        onClick={() => handleSimulator("stop")}
                        disabled={loading || creating}
                        style={{
                            ...buttonStyle,
                            background: "#c62828"
                        }}
                    >
                        Stop Simulator
                    </button>

                    <button
                        onClick={loadStatus}
                        disabled={loading || creating}
                        style={{
                            ...buttonStyle,
                            background: "#334155"
                        }}
                    >
                        Refresh Status
                    </button>
                </div>
            </div>

            {/* Success and Error Messages */}
            {message && (
                <p style={{
                    color: "green",
                    marginTop: "15px",
                    fontWeight: "bold"
                }}>
                    {message}
                </p>
            )}

            {error && (
                <p style={{
                    color: "red",
                    marginTop: "15px"
                }}>
                    {error}
                </p>
            )}
        </div>
    );
}

export default AdminDashboard;