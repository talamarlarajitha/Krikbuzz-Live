import React, { useEffect, useState } from "react";
import { API_URL } from "./config";

function AskMatch() {
    const [matches, setMatches] = useState([]);
    const [matchId, setMatchId] = useState("");
    const [question, setQuestion] = useState("");
    const [answer, setAnswer] = useState("");
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    const token = localStorage.getItem("token");

    useEffect(() => {
        async function loadMatches() {
            try {
                const response = await fetch(
                    `${API_URL}/api/matches`,
                    {
                        headers: {
                            Authorization: `Bearer ${token}`
                        }
                    }
                );

                if (!response.ok) {
                    throw new Error("Unable to load matches.");
                }

                const data = await response.json();
                setMatches(data);

                if (data.length > 0) {
                    setMatchId(String(data[0].id));
                }
            } catch (err) {
                setError(err.message);
            }
        }

        loadMatches();
    }, [token]);

    const askQuestion = async (selectedQuestion) => {
        const text = (selectedQuestion || question).trim();

        if (!text || !matchId) return;

        setQuestion(text);
        setAnswer("");
        setError("");
        setLoading(true);

        try {
            const response = await fetch(
                `${API_URL}/api/matches/${matchId}/ask`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json",
                        Authorization: `Bearer ${token}`
                    },
                    body: JSON.stringify({
                        question: text
                    })
                }
            );

            const data = await response.json();

            if (!response.ok) {
                throw new Error(data.message || "Unable to answer your question.");
            }

            setAnswer(data.answer || "No answer was returned.");
        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    };

    const suggestions = [
        "How many runs have been scored?",
        "How many wickets have fallen?",
        "How many fours and sixes?",
        "What happened in the last over?",
        "How many overs are completed?"
    ];

    return (
        <div style={{
            padding: "25px",
            maxWidth: "900px",
            margin: "0 auto"
        }}>
            <p style={{ color: "#64748b", fontWeight: "600" }}>
                KRIKBUZZ LIVE / CRICKET AI ASSISTANT
            </p>

            <h1>Ask Match 🏏</h1>

            <p>
                Ask questions about the match and get answers based on
                recorded match data.
            </p>

            <div style={{ marginTop: "25px" }}>
                <label htmlFor="ask-match">Select Match</label>
                <br />

                <select
                    id="ask-match"
                    value={matchId}
                    onChange={e => setMatchId(e.target.value)}
                    style={{
                        padding: "12px",
                        width: "100%",
                        marginTop: "8px",
                        borderRadius: "8px"
                    }}
                >
                    {matches.map(match => (
                        <option key={match.id} value={match.id}>
                            {match.teamA} vs {match.teamB}
                        </option>
                    ))}
                </select>
            </div>

            <section style={{ marginTop: "30px" }}>
                <h3>Suggested Questions</h3>

                <div style={{
                    display: "flex",
                    flexWrap: "wrap",
                    gap: "10px"
                }}>
                    {suggestions.map(item => (
                        <button
                            key={item}
                            onClick={() => askQuestion(item)}
                            disabled={loading || !matchId}
                            style={{
                                padding: "10px 14px",
                                borderRadius: "20px",
                                border: "1px solid #cbd5e1",
                                cursor: "pointer",
                                background: "#ffffff"
                            }}
                        >
                            {item}
                        </button>
                    ))}
                </div>
            </section>

            <form
                onSubmit={e => {
                    e.preventDefault();
                    askQuestion();
                }}
                style={{ marginTop: "25px" }}
            >
                <label htmlFor="match-question">
                    Ask your own question
                </label>

                <textarea
                    id="match-question"
                    value={question}
                    onChange={e => setQuestion(e.target.value)}
                    placeholder="Example: How many runs has India scored?"
                    rows="3"
                    style={{
                        width: "100%",
                        padding: "14px",
                        marginTop: "10px",
                        borderRadius: "10px",
                        boxSizing: "border-box"
                    }}
                />

                <button
                    type="submit"
                    disabled={loading || !matchId || !question.trim()}
                    style={{
                        marginTop: "12px",
                        padding: "12px 24px",
                        border: "none",
                        borderRadius: "8px",
                        background: "#2563eb",
                        color: "white",
                        cursor: "pointer"
                    }}
                >
                    {loading ? "Finding answer..." : "Ask Match →"}
                </button>
            </form>

            {error && (
                <p style={{ color: "red", marginTop: "20px" }}>
                    {error}
                </p>
            )}

            {answer && (
                <section style={{
                    marginTop: "25px",
                    padding: "20px",
                    borderRadius: "12px",
                    background: "#eff6ff"
                }}>
                    <h3>🏏 Match Assistant Answer</h3>
                    <p>{answer}</p>
                    <small>Based on recorded match data.</small>
                </section>
            )}
        </div>
    );
}

export default AskMatch;