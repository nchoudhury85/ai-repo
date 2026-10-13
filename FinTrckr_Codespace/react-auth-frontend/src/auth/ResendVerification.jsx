import { useState } from "react";
import { apiClient } from "../api/client";

// Shown when login is refused with code EMAIL_NOT_VERIFIED, and after registration.
// The backend always answers 202 here (whether or not the address exists), so the success
// copy deliberately doesn't promise that an email was sent.
export default function ResendVerification({ email }) {
  const [state, setState] = useState("idle"); // idle | sending | sent | error

  async function resend() {
    setState("sending");
    try {
      await apiClient.post("/api/auth/resend-verification", { email: email.trim() });
      setState("sent");
    } catch (err) {
      setState(err.response?.status === 429 ? "throttled" : "error");
    }
  }

  return (
    <div className="resend-verification">
      {state === "sent" ? (
        <p role="status">If that address has an unverified account, a new link is on its way.</p>
      ) : (
        <button type="button" className="button-secondary" onClick={resend} disabled={state === "sending" || !email}>
          {state === "sending" ? "Sending…" : "Resend verification email"}
        </button>
      )}
      {state === "throttled" && <p role="alert">Too many requests. Wait a minute and try again.</p>}
      {state === "error" && <p role="alert">Couldn't send right now. Try again shortly.</p>}
    </div>
  );
}
