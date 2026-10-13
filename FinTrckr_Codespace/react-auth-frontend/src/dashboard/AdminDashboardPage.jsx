import { useEffect, useState } from "react";
import { dashboardClient } from "../api/dashboardClient";
import DashboardTopbar from "./DashboardTopbar";
import MoneyHandledChart from "./MoneyHandledChart";
import AdminUsersPanel from "./AdminUsersPanel";
import { formatCurrency } from "./format";
import "../auth/auth.css";
import "./dashboard.css";

export default function AdminDashboardPage() {
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    let cancelled = false;

    dashboardClient
      .get("/api/dashboard/admin/overview")
      .then((res) => {
        if (!cancelled) setData(res.data);
      })
      .catch(() => {
        if (!cancelled) setError("Couldn't load admin analytics right now.");
      });

    return () => {
      cancelled = true;
    };
  }, []);

  return (
    <div className="dashboard-shell">
      <DashboardTopbar />
      <div className="dashboard-body">
        <h1 className="dashboard-heading">Admin overview</h1>
        <p className="dashboard-lede">Users and money handled across the whole platform.</p>

        {error && <p className="dashboard-state-message error">{error}</p>}

        {!data && !error && <p className="dashboard-state-message">Loading…</p>}

        {data && (
          <>
            <div className="kpi-row">
              <div className="kpi-card">
                <p className="kpi-label">Total users</p>
                <p className="kpi-value">{data.totalUsers.toLocaleString()}</p>
              </div>
              <div className="kpi-card">
                <p className="kpi-label">Money handled this week</p>
                <p className="kpi-value">{formatCurrency(data.moneyHandledThisWeek)}</p>
              </div>
              <div className="kpi-card">
                <p className="kpi-label">Money handled this month</p>
                <p className="kpi-value">{formatCurrency(data.moneyHandledThisMonth)}</p>
              </div>
            </div>

            <MoneyHandledChart
              title="Money handled — all users"
              weeklySeries={data.weeklySeries}
              monthlySeries={data.monthlySeries}
            />
          </>
        )}
        <AdminUsersPanel />
      </div>
    </div>
  );
}
