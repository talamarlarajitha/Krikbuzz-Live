import React, { useState } from "react";
import "./App.css";

import Login from "./Login";
import Signup from "./Signup";
import LiveMatches from "./LiveMatches";
import SmartCatchup from "./SmartCatchup";
import AskMatch from "./AskMatch";
import Predictions from "./Predictions";
import FanDashboard from "./FanDashboard";
import MatchAnalytics from "./MatchAnalytics";
import MatchSummary from "./MatchSummary";
import AdminDashboard from "./AdminDashboard";
import FanCommunity from "./FanCommunity";

function App() {
    const [user, setUser] = useState(() => {
        try {
            return JSON.parse(localStorage.getItem("user")) || null;
        } catch {
            return null;
        }
    });

    const [page, setPage] = useState("Home");
    const [menuOpen, setMenuOpen] = useState(false);

    const goTo = (name) => {
        setPage(name);
        setMenuOpen(false);
    };

    const isAdmin =
        String(user?.role || "").toUpperCase() === "ADMIN";

    const handleLogin = (loggedInUser) => {
        setUser(loggedInUser);
        setPage("Home");
    };

    const handleSignup = (newUser) => {
        setUser(newUser);
        setPage("Home");
    };

    const handleLogout = () => {
        localStorage.removeItem("token");
        localStorage.removeItem("user");
        setUser(null);
        setPage("Home");
    };

    if (!user && page === "Signup") {
        return (
            <Signup
                onSignup={handleSignup}
                onLogin={() => setPage("Login")}
            />
        );
    }

    if (!user) {
        return (
            <Login
                onLogin={handleLogin}
                onSignup={() => setPage("Signup")}
            />
        );
    }

    const menuItems = [
        ["Home", "🏠 Home"],
        ["Live Matches", "🏏 Live Matches"],
        ["Match Analytics", "📊 Match Analytics"],
        ["Predictions", "🎯 Predictions"],
        ["Personal Dashboard", "👤 Personal Dashboard"],
        ["Smart Match Catch-up", "📺 Smart Match Catch-up"],
        ["Fan Community", "💬 Fan Community"],
        ["Ask Match", "✨ Ask Match"],
        ["AI Match Summary", "🧠 AI Match Summary"]
    ];

    if (isAdmin) {
        menuItems.push(["Admin Dashboard", "⚙️ Admin Dashboard"]);
    }

    return (
        <div className="app-container">
            {menuOpen && (
                <div
                    className="sidebar-overlay"
                    onClick={() => setMenuOpen(false)}
                />
            )}

            <aside className={`sidebar ${menuOpen ? "open" : ""}`}>
                <button
                    className="sidebar-close"
                    onClick={() => setMenuOpen(false)}
                    aria-label="Close menu"
                >
                    ✕
                </button>

                <div className="brand">
                    🏏 Krikbuzz <b>Live</b>
                </div>

                <p className="menu-heading">MAIN MENU</p>

                <nav>
                    {menuItems.map(([name, label]) => (
                        <button
                            key={name}
                            className={`nav-item ${
                                page === name ? "active" : ""
                            }`}
                            onClick={() => goTo(name)}
                        >
                            {label}
                        </button>
                    ))}
                </nav>

                <div className="sidebar-bottom">
                    <div className="ai-card">
                        <span>✨ AI POWERED</span>
                        <h3>Cricket, made smarter.</h3>
                        <p>
                            Experience every moment with match insights.
                        </p>
                    </div>

                    <p className="version">Krikbuzz Live v1.0</p>
                </div>
            </aside>

            <main className="main-content">
                <header
                    className={`topbar ${page !== "Home" ? "topbar-banner" : ""}`}
                >
                    <button
                        className="menu-toggle"
                        onClick={() => setMenuOpen(true)}
                        aria-label="Open menu"
                    >
                        ☰
                    </button>

                    <div className="topbar-title">
                        <p className="breadcrumb">
                            CRICKET / {page.toUpperCase()}
                        </p>
                        <h2>{page}</h2>
                    </div>

                    <div className="profile">
                        <div className="avatar">
                            {user.name?.charAt(0)?.toUpperCase() || "F"}
                        </div>

                        <div>
                            <strong>{user.name}</strong>
                            <small>
                                {isAdmin ? "Administrator" : "Cricket Fan"}
                            </small>
                        </div>

                        <button
                            className="logout-button"
                            onClick={handleLogout}
                        >
                            Logout
                        </button>
                    </div>
                </header>

                {page === "Home" && (
                    <section className="welcome-section">
                        <div>
                            <p className="eyebrow">
                                WELCOME TO KRIKBUZZ LIVE
                            </p>

                            <h1>
                                Every ball.
                                <br />
                                <span>Every moment.</span> Every insight.
                            </h1>

                            <p className="welcome-description">
                                Your ultimate destination for live cricket
                                scores, predictions and match insights.
                            </p>

                            <button
                                className="primary-button"
                                onClick={() => goTo("Live Matches")}
                            >
                                Explore Live Matches →
                            </button>
                        </div>
                    </section>
                )}

                {page === "Home" && (
                    <section className="home-cards">
                        {[
                            ["Live Matches", "/cricket-stadium.jpg", "🔴 LIVE", "Ball-by-ball scores", "Follow every ball as it happens."],
                            ["Predictions", "/cricket-batting.jpg", "🎯 PLAY", "Predict the next ball", "Guess runs and wickets, climb the leaderboard."],
                            ["Fan Community", "/cricket-fans.jpg", "💬 CHAT", "Talk with fans", "Cheer your team with fans in real time."]
                        ].map(([target, img, tag, title, text]) => (
                            <button
                                key={target}
                                className="home-card"
                                style={{ backgroundImage: `linear-gradient(180deg, rgba(8,20,35,0.1) 20%, rgba(8,20,35,0.92) 100%), url(${img})` }}
                                onClick={() => goTo(target)}
                            >
                                <span className="home-card-tag">{tag}</span>
                                <h3>{title}</h3>
                                <p>{text}</p>
                            </button>
                        ))}
                    </section>
                )}

                {page === "Live Matches" && <LiveMatches />}

                {page === "Match Analytics" && <MatchAnalytics />}

                {page === "Predictions" && <Predictions />}

                {page === "Personal Dashboard" && <FanDashboard />}

                {page === "Smart Match Catch-up" && <SmartCatchup />}

                {page === "Fan Community" && <FanCommunity />}

                {page === "Ask Match" && <AskMatch />}

                {page === "AI Match Summary" && <MatchSummary />}

                {page === "Admin Dashboard" && isAdmin && (
                    <AdminDashboard />
                )}

                <footer>
                    <span>© 2026 Krikbuzz Live</span>
                    <span>
                        Cricket insights • Built for Cricket Fans
                    </span>
                </footer>
            </main>
        </div>
    );
}

export default App;