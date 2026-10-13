import { useEffect, useRef, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { useAuth } from "./AuthContext";
import "./auth.css";

// The backend's OAuth2LoginSuccessHandler redirects here with either:
//   ?access_token=...   (success — the short-lived access token only)
//   ?error=...          (Google login failed or was cancelled)
//
// There is no refresh_token param: the backend delivers that as an httpOnly cookie on the
// redirect response itself, so it never appears in a URL, history entry, or Referer header.
export default function OAuth2RedirectHandler() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { setSessionFromAccessToken } = useAuth();
  const [status, setStatus] = useState("processing");
  const handled = useRef(false);

  useEffect(() => {
    if (handled.current) return undefined;
    handled.current = true;

    const accessToken = searchParams.get("access_token");
    const error = searchParams.get("error");

    if (error || !accessToken) {
      setStatus("error");
      const timeout = setTimeout(() => navigate("/login", { replace: true }), 2000);
      return () => clearTimeout(timeout);
    }

    setSessionFromAccessToken(accessToken);
    // replace: true swaps this history entry for /dashboard, so the URL carrying the token
    // leaves the address bar and the back-button history in the same step.
    navigate("/dashboard", { replace: true });
    return undefined;
  }, [searchParams, navigate, setSessionFromAccessToken]);

  return (
    <div className="redirect-status">
      <div className="redirect-status-inner">
        <h2 style={{ fontFamily: "var(--font-serif)", fontWeight: 400, margin: 0 }}>
          {status === "error" ? "Couldn't complete sign-in" : "Signing you in"}
        </h2>
        <p>
          {status === "error"
            ? "Redirecting you back to log in."
            : "Just a moment while we finish connecting your account."}
        </p>
      </div>
    </div>
  );
}
