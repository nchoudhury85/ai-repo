import { Link } from "react-router-dom";
import ResendVerification from "./ResendVerification";

export default function CheckEmailNotice({ email }) {
  return (
    <>
      <h2 className="auth-form-heading">Check your email</h2>
      <p className="auth-form-lede">
        We sent a verification link to <strong>{email}</strong>. Open it to activate your account — it expires in 24 hours.
      </p>
      <ResendVerification email={email} />
      <p className="auth-form-lede">
        Verified already? <Link to="/login">Log in</Link>
      </p>
    </>
  );
}
