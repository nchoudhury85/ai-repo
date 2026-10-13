import { useState } from "react";
import { Link } from "react-router-dom";
import AuthLayout from "./AuthLayout";
import GoogleAuthButton from "./GoogleAuthButton";
import { useAuth } from "./AuthContext";
import CheckEmailNotice from "./CheckEmailNotice";

export default function RegisterPage() {
  const { register } = useAuth();

  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState(null);
  const [registeredEmail, setRegisteredEmail] = useState(null);

  function validate() {
    const errors = {};
    if (!name.trim()) errors.name = "Enter your name.";
    if (!/^\S+@\S+\.\S+$/.test(email)) errors.email = "Enter a valid email.";
    if (password.length < 8) errors.password = "Use at least 8 characters.";
    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setErrorMessage(null);
    if (!validate()) return;

    setSubmitting(true);
    try {
      await register({ name, email, password });
      setRegisteredEmail(email.trim());
    } catch (err) {
      const message = err.response?.data?.message || "Something went wrong. Try again.";
      setErrorMessage(message);
    } finally {
      setSubmitting(false);
    }
  }

  if (registeredEmail) {
    return (
      <AuthLayout headline="Almost there." subhead="One quick check that this address is really yours.">
        <CheckEmailNotice email={registeredEmail} />
      </AuthLayout>
    );
  }

  return (
    <AuthLayout
      headline="Every dollar, accounted for."
      subhead="Connect your accounts once. Track spending, subscriptions, and trends from a single view."
    >
      <h2 className="auth-form-heading">Create an account</h2>
      <p className="auth-form-lede">
        Already have one? <Link to="/login">Log in</Link>
      </p>

      {errorMessage && <div className="error-banner">{errorMessage}</div>}

      <form onSubmit={handleSubmit} noValidate>
        <div className="field">
          <label htmlFor="name">Name</label>
          <input id="name" type="text" autoComplete="name" value={name} onChange={(e) => setName(e.target.value)} />
          {fieldErrors.name && <div className="field-error">{fieldErrors.name}</div>}
        </div>

        <div className="field">
          <label htmlFor="email">Email</label>
          <input
            id="email"
            type="email"
            autoComplete="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />
          {fieldErrors.email && <div className="field-error">{fieldErrors.email}</div>}
        </div>

        <div className="field">
          <label htmlFor="password">Password</label>
          <input
            id="password"
            type="password"
            autoComplete="new-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
          {fieldErrors.password && <div className="field-error">{fieldErrors.password}</div>}
        </div>

        <button className="button-primary" type="submit" disabled={submitting}>
          {submitting ? "Creating account…" : "Create account"}
        </button>
      </form>

      <div className="divider">or</div>

      <GoogleAuthButton label="Sign up with Google" />
    </AuthLayout>
  );
}
