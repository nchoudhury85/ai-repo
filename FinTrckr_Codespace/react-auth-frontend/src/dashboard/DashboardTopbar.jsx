import { Link, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";

export default function DashboardTopbar() {
  const { logout, user } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  async function handleLogout() {
    // logout() is async now: it revokes the refresh token on the server before clearing
    // local state, so wait for it before leaving the page.
    await logout();
    navigate("/login", { replace: true });
  }

  return (
    <div className="dashboard-topbar">
      <div style={{ display: "flex", alignItems: "center", gap: "40px" }}>
        <div className="dashboard-topbar-mark">Ledger</div>
        <nav className="dashboard-topbar-nav">
          <Link className={location.pathname === "/dashboard" ? "active" : ""} to="/dashboard">
            Dashboard
          </Link>
          <Link className={location.pathname === "/tracker" ? "active" : ""} to="/tracker">
            Tracker
          </Link>
        </nav>
      </div>
      <div className="dashboard-topbar-right">
        {user?.email && <span>{user.email}</span>}
        <button onClick={handleLogout}>Log out</button>
      </div>
    </div>
  );
}
