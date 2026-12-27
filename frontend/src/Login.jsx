import React, { useState } from "react";
import { API_URL } from "./config";
import "./Login.css";

function Login({ onLogin, onSignup }) {
    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [error, setError] = useState("");

    const handleSubmit = async (e) => {
        e.preventDefault();
        setError("");

        try {
            const response = await fetch(`${API_URL}/api/auth/login`, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({ email, password })
            });

            const data = await response.json().catch(() => ({}));

            if (!response.ok) {
                setError(data.message || "Invalid email or password");
                return;
            }

            localStorage.setItem("token", data.token);
            localStorage.setItem("user", JSON.stringify(data.user));

            onLogin(data.user);
        } catch {
            setError("Unable to connect to server. Please try again.");
        }
    };

    return (
        <div className="auth-page">
            <div className="auth-brand">
                🏏 Krikbuzz <span>Live</span>
            </div>

            <div className="auth-card">
                <div className="auth-icon">🏏</div>

                <h1>Welcome Back!</h1>
                <p className="auth-subtitle">
                    Login to experience cricket like never before.
                </p>

                <form onSubmit={handleSubmit}>
                    <label>Email Address</label>
                    <input
                        type="email"
                        placeholder="Enter your email"
                        value={email}
                        onChange={(e) => setEmail(e.target.value)}
                        required
                    />

                    <label>Password</label>
                    <input
                        type="password"
                        placeholder="Enter your password"
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        required
                    />

                    {error && <p className="auth-error">{error}</p>}

                    <button type="submit" className="auth-submit">
                        Login →
                    </button>
                </form>

                <p className="auth-switch">
                    Don't have an account?
                    <button onClick={onSignup}> Sign up</button>
                </p>
            </div>

            <p className="auth-footer">
                © 2026 Krikbuzz Live. All rights reserved.
            </p>
        </div>
    );
}

export default Login;
