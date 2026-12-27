import React, { useCallback, useEffect, useRef, useState } from "react";
import { Client } from "@stomp/stompjs";
import "./FanCommunity.css";

const API_URL = "http://localhost:8080";
const WS_URL = "ws://localhost:8080/ws";

function FanCommunity() {
    const [messages, setMessages] = useState([]);
    const [message, setMessage] = useState("");
    const [loading, setLoading] = useState(true);
    const [sending, setSending] = useState(false);
    const [error, setError] = useState("");
    const [connection, setConnection] = useState("Connecting");

    const clientRef = useRef(null);
    const bottomRef = useRef(null);

    const getToken = () => localStorage.getItem("token");

    const addMessage = useCallback((newMessage) => {
        if (!newMessage?.id) return;

        setMessages((previous) => {
            if (previous.some((item) => item.id === newMessage.id)) {
                return previous;
            }

            return [...previous, newMessage].sort(
                (a, b) =>
                    new Date(a.createdAt) - new Date(b.createdAt)
            );
        });
    }, []);

    const loadMessages = useCallback(async (showLoading = true) => {
        try {
            if (showLoading) {
                setLoading(true);
            }
            setError("");

            const token = getToken();
            if (!token) {
                setError("Please log in to view chat messages.");
                return;
            }

            const response = await fetch(`${API_URL}/api/chat/messages`, {
                headers: {
                    Authorization: `Bearer ${token}`
                }
            });

            if (!response.ok) {
                throw new Error(
                    response.status === 401
                        ? "Your session expired. Please log in again."
                        : "Unable to load chat messages."
                );
            }

            const data = await response.json();
            setMessages(Array.isArray(data) ? data.reverse() : []);
        } catch (err) {
            setError(err.message || "Unable to connect to chat.");
        } finally {
            if (showLoading) {
                setLoading(false);
            }
        }
    }, []);

    useEffect(() => {
        void loadMessages(true);
    }, [loadMessages]);

    useEffect(() => {
        const token = getToken();
        if (!token) return;

        const client = new Client({
            brokerURL: WS_URL,
            reconnectDelay: 5000,

            connectHeaders: {
                Authorization: `Bearer ${token}`
            },

            onConnect: () => {
                setConnection("Connected");

                client.subscribe("/topic/chat", (frame) => {
                    try {
                        const incoming = JSON.parse(frame.body);
                        addMessage(incoming);
                    } catch {
                        console.error("Invalid chat message received.");
                    }
                });

                // Recover any messages sent while disconnected.
                void loadMessages(false);
            },

            onDisconnect: () => {
                setConnection("Disconnected");
            },

            onWebSocketClose: () => {
                setConnection("Reconnecting");
            },

            onStompError: () => {
                setConnection("Connection error");
            },

            onWebSocketError: () => {
                setConnection("Connection error");
            }
        });

        clientRef.current = client;
        client.activate();

        return () => {
            client.deactivate();
            clientRef.current = null;
        };
    }, [addMessage, loadMessages]);

    useEffect(() => {
        bottomRef.current?.scrollIntoView({
            behavior: "smooth",
            block: "end"
        });
    }, [messages]);

    const handleSend = async (event) => {
        event.preventDefault();

        const cleanedMessage = message.trim();

        if (!cleanedMessage || sending) return;

        if (cleanedMessage.length > 500) {
            setError("Messages cannot exceed 500 characters.");
            return;
        }

        const token = getToken();
        if (!token) {
            setError("Please log in to send messages.");
            return;
        }

        try {
            setSending(true);
            setError("");

            const response = await fetch(`${API_URL}/api/chat/messages`, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    Authorization: `Bearer ${token}`
                },
                body: JSON.stringify({
                    message: cleanedMessage
                })
            });

            const data = await response.json().catch(() => ({}));

            if (!response.ok) {
                throw new Error(
                    data.message ||
                    (response.status === 422
                        ? "Your message was blocked by moderation."
                        : response.status === 429
                            ? "Please wait before sending another message."
                            : response.status === 503
                                ? "AI moderation is unavailable or not configured."
                                : response.status === 401
                                    ? "Your session expired. Please log in again."
                                    : "Unable to send your message.")
                );
            }

            addMessage(data);
            setMessage("");
        } catch (err) {
            setError(err.message || "Message could not be sent.");
        } finally {
            setSending(false);
        }
    };

    const formatTime = (date) => {
        if (!date) return "";

        return new Date(date).toLocaleTimeString([], {
            hour: "2-digit",
            minute: "2-digit"
        });
    };

    return (
        <div className="community-page">
            <section className="community-header">
                <div>
                    <p className="community-eyebrow">FAN COMMUNITY</p>
                    <h1>Cricket Fans Hub</h1>
                    <p>
                        Share match reactions, celebrate big moments
                        and connect with cricket fans.
                    </p>
                </div>

                <div className={`connection-status ${
                    connection === "Connected" ? "online" : "offline"
                }`}>
                    <span className="connection-dot"></span>
                    {connection}
                </div>
            </section>

            <section className="chat-card">
                <div className="chat-heading">
                    <div>
                        <h2>Live Fan Chat</h2>
                        <p>Join the conversation with other fans.</p>
                    </div>
                    <span className="chat-live-label">● LIVE CHAT</span>
                </div>

                <div
                    className="chat-messages"
                    aria-live="polite"
                    aria-label="Chat messages"
                >
                    {loading && (
                        <div className="chat-state">
                            Loading messages...
                        </div>
                    )}

                    {!loading && messages.length === 0 && (
                        <div className="chat-state">
                            <span>🏏</span>
                            <h3>Start the conversation!</h3>
                            <p>Be the first fan to send a message.</p>
                        </div>
                    )}

                    {!loading && messages.map((item) => (
                        <article className="chat-message" key={item.id}>
                            <div className="chat-avatar">
                                {item.senderName?.charAt(0)?.toUpperCase() || "F"}
                            </div>

                            <div className="chat-message-content">
                                <div className="chat-message-meta">
                                    <strong>{item.senderName || "Cricket Fan"}</strong>
                                    <time>{formatTime(item.createdAt)}</time>
                                </div>
                                <p>{item.message}</p>
                            </div>
                        </article>
                    ))}

                    <div ref={bottomRef}></div>
                </div>

                {error && (
                    <div className="chat-error" role="alert">
                        {error}
                    </div>
                )}

                <form className="chat-input-area" onSubmit={handleSend}>
                    <label className="sr-only" htmlFor="chat-message">
                        Write your message
                    </label>

                    <input
                        id="chat-message"
                        type="text"
                        placeholder="Share your cricket thoughts..."
                        value={message}
                        onChange={(event) => setMessage(event.target.value)}
                        maxLength={500}
                        disabled={sending}
                    />

                    <button
                        type="submit"
                        disabled={sending || !message.trim()}
                    >
                        {sending ? "Sending..." : "Send ➤"}
                    </button>
                </form>

                <div className="chat-footer">
                    <span>Be respectful. Keep the cricket spirit alive.</span>
                    <span>{message.length}/500</span>
                </div>
            </section>
        </div>
    );
}

export default FanCommunity;