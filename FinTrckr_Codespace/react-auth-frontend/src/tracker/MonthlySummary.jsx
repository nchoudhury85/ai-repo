import { useEffect, useState } from "react";
import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid } from "recharts";
import { transactionClient } from "../api/transactionClient";
import { formatCurrency } from "../dashboard/format";
import { capitalize } from "./categories";

function currentMonthValue() {
  return new Date().toISOString().slice(0, 7); // "2026-09"
}

export default function MonthlySummary() {
  const [month, setMonth] = useState(currentMonthValue());
  const [summary, setSummary] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    let cancelled = false;
    setError(null);
    transactionClient
      .get("/api/transactions/summary", { params: { month } })
      .then((res) => {
        if (!cancelled) setSummary(res.data);
      })
      .catch(() => {
        if (!cancelled) setError("Couldn't load the summary for this month.");
      });
    return () => {
      cancelled = true;
    };
  }, [month]);

  const chartData = (summary?.spendingByCategory || []).map((c) => ({
    category: capitalize(c.category),
    amount: Number(c.amount),
  }));

  const exceededAlerts = (summary?.budgetAlerts || []).filter((a) => a.exceeded);

  return (
    <div>
      <div className="month-picker">
        <label htmlFor="month" style={{ fontSize: 13, color: "var(--text-muted)" }}>
          Month
        </label>
        <input id="month" type="month" value={month} onChange={(e) => setMonth(e.target.value)} />
      </div>

      {error && <p className="dashboard-state-message error">{error}</p>}

      {exceededAlerts.map((alert) => (
        <div className="alert-banner" key={alert.category}>
          Over budget on {capitalize(alert.category)}: spent {formatCurrency(alert.spent)} of a{" "}
          {formatCurrency(alert.limit)} limit.
        </div>
      ))}

      {summary && (
        <>
          <div className="kpi-row">
            <div className="kpi-card">
              <p className="kpi-label">Income this month</p>
              <p className="kpi-value">{formatCurrency(summary.totalIncome)}</p>
            </div>
            <div className="kpi-card">
              <p className="kpi-label">Spent this month</p>
              <p className="kpi-value">{formatCurrency(summary.totalExpense)}</p>
            </div>
            <div className="kpi-card">
              <p className="kpi-label">Balance this month</p>
              <p className="kpi-value">{formatCurrency(summary.balance)}</p>
            </div>
          </div>

          <div className="chart-section">
            <div className="chart-section-header">
              <h3 className="chart-section-title">Spending by category</h3>
            </div>
            <div className="chart-frame">
              {chartData.length === 0 ? (
                <p className="dashboard-state-message">No expenses recorded this month yet.</p>
              ) : (
                <ResponsiveContainer width="100%" height={260}>
                  <BarChart data={chartData} layout="vertical" margin={{ top: 8, right: 24, left: 8, bottom: 8 }}>
                    <CartesianGrid stroke="var(--line)" horizontal={false} />
                    <XAxis
                      type="number"
                      tick={{ fontSize: 12, fill: "var(--text-muted)" }}
                      axisLine={{ stroke: "var(--line)" }}
                      tickLine={false}
                      tickFormatter={(v) => formatCurrency(v)}
                    />
                    <YAxis
                      type="category"
                      dataKey="category"
                      tick={{ fontSize: 12, fill: "var(--text-muted)" }}
                      axisLine={false}
                      tickLine={false}
                      width={90}
                    />
                    <Tooltip formatter={(value) => formatCurrency(value)} />
                    <Bar dataKey="amount" fill="var(--sage-600)" radius={[0, 2, 2, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              )}
            </div>
          </div>
        </>
      )}
    </div>
  );
}
