const rawApiUrl = import.meta.env.VITE_API_URL || "http://localhost:8080";

export const API_URL = rawApiUrl.replace(/\/+$/, "");

const derivedWsUrl = `${API_URL.replace(/^http/i, "ws")}/ws`;

export const WS_URL = (import.meta.env.VITE_WS_URL || derivedWsUrl).replace(/\/+$/, "");
