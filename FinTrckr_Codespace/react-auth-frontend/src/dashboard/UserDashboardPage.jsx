import { useEffect, useState } from "react";
import { dashboardClient } from "../api/dashboardClient";
import DashboardTopbar from "./DashboardTopbar";
import MoneyHandledChart from "./MoneyHandledChart";
import { formatCurrency } from "./format";
import "../auth/auth.css";
import "./dashboard.css";

export default function UserDashboardPage() {
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    let cancelled = false;

    // Note there's no id in this URL — the backend reads it from the caller's own JWT,
    // so this request can only ever return the signed-in user's figures.
    dashboardClient
      .get("/api/dashboard/user/overview")
      .then((res) => {
        if (!cancelled) setData(res.data);
      })
      .catch(() => {
        if (!cancelled) setError("Couldn't load your analytics right now.");
      });

    return () => {
      cancelled = true;
    };
  }, []);

  return (
    <div className="dashboard-shell">
      <DashboardTopbar />
      <div className="dashboard-body">
        <h1 className="dashboard-heading">Your money, at a glance</h1>
        <p className="dashboard-lede">What you've handled this week and this month.</p>

        {error && <p className="dashboard-state-message error">{error}</p>}

        {!data && !error && <p className="dashboard-state-message">Loading…</p>}

        {data && (
          <>
            <div className="kpi-row">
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
              title="Your money handled"
              weeklySeries={data.weeklySeries}
              monthlySeries={data.monthlySeries}
            />
          </>
        )}
      </div>
    </div>
  );
}
