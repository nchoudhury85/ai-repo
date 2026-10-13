import { useState } from "react";
import { apiClient } from "../api/client";

// Promote / demote by email. UX only — the server enforces ROLE_ADMIN, refuses self-changes,
// unverified targets and demoting the last admin.
export default function AdminUsersPanel() {
  const [email, setEmail] = useState("");
  const [found, setFound] = useState(null);
  const [message, setMessage] = useState(null);
  const [busy, setBusy] = useState(false);

  async function lookup(e) {
    e.preventDefault();
    setMessage(null);
    setFound(null);
    setBusy(true);
    try {
      const { data } = await apiClient.get("/api/auth/admin/users/lookup", { params: { email: email.trim() } });
      setFound(data);
    } catch (err) {
      setMessage(err.response?.data?.message || "Lookup failed.");
    } finally {
      setBusy(false);
    }
  }

  async function setRole(role) {
    setMessage(null);
    setBusy(true);
    try {
      const { data } = await apiClient.put(`/api/auth/admin/users/${found.id}/role`, { role });
      setFound({ ...found, role: data.role });
      setMessage(`Role updated to ${data.role}. Their sessions were signed out.`);
    } catch (err) {
      setMessage(err.response?.data?.message || "Couldn't change the role.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="admin-users-panel" aria-label="Manage admins">
      <h2>Manage admins</h2>
      <form onSubmit={lookup}>
        <label htmlFor="admin-lookup-email">User email</label>
        <input id="admin-lookup-email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
        <button type="submit" disabled={busy || !email}>Find</button>
      </form>
      {found && (
        <div className="admin-user-result">
          <p>
            <strong>{found.email}</strong> — {found.role}
            {!found.emailVerified && " (email not verified)"}
          </p>
          {found.role === "ROLE_ADMIN" ? (
            <button disabled={busy} onClick={() => setRole("ROLE_USER")}>Remove admin</button>
          ) : (
            <button disabled={busy || !found.emailVerified} onClick={() => setRole("ROLE_ADMIN")}>Make admin</button>
          )}
        </div>
      )}
      {message && <p role="status">{message}</p>}
    </section>
  );
}
