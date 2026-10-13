import { useEffect, useRef, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { apiClient } from "../api/client";
import AuthLayout from "./AuthLayout";

// The emailed link opens THIS page, which POSTs the token. Verifying on a plain GET would let
// email-security scanners that prefetch links burn the one-time token before the person clicks.
export default function VerifyEmailPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const [status, setStatus] = useState("verifying"); // verifying | verified | failed
  const [message, setMessage] = useState(null);
  const started = useRef(false);

  useEffect(() => {
    // Guard against React StrictMode's double effect: the token is single-use, so a second
    // POST would report "invalid" right after the first succeeded.
    if (started.current) return;
    started.current = true;

    const token = searchParams.get("token");
    // Remove the token from the address bar / history straight away.
    navigate("/verify-email", { replace: true });

    if (!token) {
      setStatus("failed");
      setMessage("This verification link is incomplete.");
      return;
    }

    apiClient
      .post("/api/auth/verify-email", { token })
      .then(() => setStatus("verified"))
      .catch((err) => {
        setStatus("failed");
        setMessage(err.response?.data?.message || "We couldn't verify that link. Try again shortly.");
      });
  }, [searchParams, navigate]);

  return (
    <AuthLayout headline="Verifying your email." subhead="Just a moment.">
      {status === "verifying" && <h2 className="auth-form-heading">Verifying…</h2>}
      {status === "verified" && (
        <>
          <h2 className="auth-form-heading">Email verified</h2>
          <p className="auth-form-lede">Your account is active.</p>
          <Link className="button-primary" to="/login">Log in</Link>
        </>
      )}
      {status === "failed" && (
        <>
          <h2 className="auth-form-heading">Link not valid</h2>
          <div className="error-banner">{message}</div>
          <p className="auth-form-lede">
            Request a new link from the <Link to="/login">log in page</Link>.
          </p>
        </>
      )}
    </AuthLayout>
  );
}
