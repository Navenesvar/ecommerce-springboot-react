import axios from "axios";

const api = axios.create({
    // Override in production with VITE_API_URL (see .env.example)
    baseURL: import.meta.env.VITE_API_URL || "http://localhost:8080/api"
});

// Attach the JWT to every request, so pages never have to do it by hand.
api.interceptors.request.use((config) => {
    const token = localStorage.getItem("token");
    if (token) {
        config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
});

// If the server says the token is missing/expired, log the user out and go to login.
api.interceptors.response.use(
    (response) => response,
    (error) => {
        const url = error.config?.url || "";
        const isAuthCall = url.includes("/users/login") || url.includes("/users/register");

        if (error.response?.status === 401 && !isAuthCall) {
            localStorage.removeItem("token");
            if (window.location.pathname !== "/login") {
                window.location.assign("/login");
            }
        }
        return Promise.reject(error);
    }
);

export default api;
