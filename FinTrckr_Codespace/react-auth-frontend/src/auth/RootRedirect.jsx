import { Navigate } from "react-router-dom";
import { useAuth } from "./AuthContext";
import "./auth.css";

// "/" used to redirect straight to /login. With session restore, a returning person whose
// refresh cookie is still valid should land on their dashboard instead of a login form.
export default function RootRedirect() {
  const { authed, initializing } = useAuth();

  if (initializing) {
    return (
      <div className="redirect-status">
        <div className="redirect-status-inner">
          <p>Loading…</p>
        </div>
      </div>
    );
  }

  return <Navigate to={authed ? "/dashboard" : "/login"} replace />;
}
