import React, { useState } from "react";
import { API_URL } from "./config";
import "./Signup.css";

function Signup({ onSignup, onLogin }) {
    const [name, setName] = useState("");
    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [confirmPassword, setConfirmPassword] = useState("");
    const [error, setError] = useState("");

    const handleSubmit = async (e) => {
        e.preventDefault();
        setError("");

        if (password !== confirmPassword) {
            setError("Passwords do not match.");
            return;
        }

        if (password.length < 8) {
            setError("Password must contain at least 8 characters.");
            return;
        }

        try {
            const response = await fetch(`${API_URL}/api/auth/signup`, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({ name, email, password })
            });

            const data = await response.json().catch(() => ({}));

            if (!response.ok) {
                setError(data.message || "Registration failed. Please try again.");
                return;
            }

            if (data.token && data.user) {
                localStorage.setItem("token", data.token);
                localStorage.setItem("user", JSON.stringify(data.user));
                onSignup(data.user);
            } else {
                onLogin();
            }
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

                <h1>Create Account</h1>
                <p className="auth-subtitle">
                    Join Krikbuzz Live and experience smarter cricket.
                </p>

                <form onSubmit={handleSubmit}>
                    <label>Full Name</label>
                    <input
                        type="text"
                        placeholder="Enter your full name"
                        value={name}
                        onChange={(e) => setName(e.target.value)}
                        required
                    />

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
                        placeholder="Create a password"
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        required
                    />

                    <label>Confirm Password</label>
                    <input
                        type="password"
                        placeholder="Re-enter your password"
                        value={confirmPassword}
                        onChange={(e) => setConfirmPassword(e.target.value)}
                        required
                    />

                    {error && <p className="auth-error">{error}</p>}

                    <button type="submit" className="auth-submit">
                        Create Account →
                    </button>
                </form>

                <p className="auth-switch">
                    Already have an account?
                    <button onClick={onLogin}> Login</button>
                </p>
            </div>

            <p className="auth-footer">
                © 2026 Krikbuzz Live. All rights reserved.
            </p>
        </div>
    );
}

export default Signup;
