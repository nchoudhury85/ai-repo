import { Navigate } from "react-router-dom";
import { useAuth } from "./AuthContext";
import "./auth.css";

export default function RequireAuth({ children }) {
  const { authed, initializing } = useAuth();

  // Wait for the session-restore check before deciding — otherwise a reload on /dashboard
  // redirects to /login before the refresh cookie has had a chance to prove who you are.
  if (initializing) {
    return (
      <div className="redirect-status">
        <div className="redirect-status-inner">
          <p>Loading…</p>
        </div>
      </div>
    );
  }

  if (!authed) return <Navigate to="/login" replace />;
  return children;
}
