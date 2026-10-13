import { useState } from "react";
import { useNavigate, Link } from "react-router-dom";
import AuthLayout from "./AuthLayout";
import GoogleAuthButton from "./GoogleAuthButton";
import { useAuth } from "./AuthContext";
import ResendVerification from "./ResendVerification";

export default function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState(null);
  const [needsVerification, setNeedsVerification] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    setErrorMessage(null);
    setNeedsVerification(false);

    if (!email || !password) {
      setErrorMessage("Enter your email and password to continue.");
      return;
    }

    setSubmitting(true);
    try {
      await login({ email, password });
      navigate("/dashboard");
    } catch (err) {
      if (err.response?.data?.code === "EMAIL_NOT_VERIFIED") setNeedsVerification(true);
      const message = err.response?.data?.message || "Something went wrong. Try again.";
      setErrorMessage(message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout
      headline="See where your money moves."
      subhead="One dashboard for spending, subscriptions, and the trends that matter."
    >
      <h2 className="auth-form-heading">Log in</h2>
      <p className="auth-form-lede">
        New here? <Link to="/register">Create an account</Link>
      </p>

      {errorMessage && <div className="error-banner">{errorMessage}</div>}
      {needsVerification && <ResendVerification email={email} />}

      <form onSubmit={handleSubmit} noValidate>
        <div className="field">
          <label htmlFor="email">Email</label>
          <input
            id="email"
            type="email"
            autoComplete="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />
        </div>

        <div className="field">
          <label htmlFor="password">Password</label>
          <input
            id="password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        </div>

        <button className="button-primary" type="submit" disabled={submitting}>
          {submitting ? "Logging in…" : "Log in"}
        </button>
      </form>

      <div className="divider">or</div>

      <GoogleAuthButton />
    </AuthLayout>
  );
}
