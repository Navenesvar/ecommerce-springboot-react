import { Navigate } from "react-router-dom";
import { getRoleFromToken, isLoggedIn } from "../utils/jwt";

/**
 * Wraps a page that needs login (and optionally the ADMIN role).
 * This is only a convenience for the UI: the backend enforces the real rules.
 */
function ProtectedRoute({ children, adminOnly = false }) {
    if (!isLoggedIn()) {
        return <Navigate to="/login" replace />;
    }
    if (adminOnly && getRoleFromToken() !== "ADMIN") {
        return <Navigate to="/products" replace />;
    }
    return children;
}

export default ProtectedRoute;
