// JWTs are base64URL encoded ("-" and "_" instead of "+" and "/"), which plain atob() cannot read.
const decodePayload = (token) => {
    const base64 = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), "=");
    const json = decodeURIComponent(
        atob(padded)
            .split("")
            .map((c) => "%" + c.charCodeAt(0).toString(16).padStart(2, "0"))
            .join("")
    );
    return JSON.parse(json);
};

const readPayload = () => {
    const token = localStorage.getItem("token");
    if (!token) return null;

    try {
        const payload = decodePayload(token);

        // Treat an expired token as "not logged in".
        if (payload.exp && payload.exp * 1000 < Date.now()) {
            localStorage.removeItem("token");
            return null;
        }
        return payload;
    } catch {
        return null;
    }
};

export const isLoggedIn = () => readPayload() !== null;

export const getRoleFromToken = () => readPayload()?.role ?? null;
