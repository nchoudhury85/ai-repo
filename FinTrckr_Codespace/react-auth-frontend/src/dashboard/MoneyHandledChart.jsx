import { useState } from "react";
import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid } from "recharts";
import { formatCurrency, formatPeriodLabel } from "./format";

export default function MoneyHandledChart({ title, weeklySeries, monthlySeries }) {
  const [granularity, setGranularity] = useState("week");
  const series = granularity === "week" ? weeklySeries : monthlySeries;

  const data = (series || []).map((point) => ({
    label: formatPeriodLabel(point.periodStart, granularity),
    amount: Number(point.amount),
  }));

  return (
    <div className="chart-section">
      <div className="chart-section-header">
        <h3 className="chart-section-title">{title}</h3>
        <div className="granularity-toggle">
          <button
            className={granularity === "week" ? "active" : ""}
            onClick={() => setGranularity("week")}
          >
            Weekly
          </button>
          <button
            className={granularity === "month" ? "active" : ""}
            onClick={() => setGranularity("month")}
          >
            Monthly
          </button>
        </div>
      </div>

      <div className="chart-frame">
        {data.length === 0 ? (
          <p className="dashboard-state-message">No transactions in this period yet.</p>
        ) : (
          <ResponsiveContainer width="100%" height={260}>
            <BarChart data={data} margin={{ top: 8, right: 8, left: 8, bottom: 8 }}>
              <CartesianGrid stroke="var(--line)" vertical={false} />
              <XAxis dataKey="label" tick={{ fontSize: 12, fill: "var(--text-muted)" }} axisLine={{ stroke: "var(--line)" }} tickLine={false} />
              <YAxis
                tick={{ fontSize: 12, fill: "var(--text-muted)" }}
                axisLine={false}
                tickLine={false}
                tickFormatter={(v) => formatCurrency(v)}
                width={70}
              />
              <Tooltip formatter={(value) => formatCurrency(value)} labelStyle={{ color: "var(--text-on-paper)" }} />
              <Bar dataKey="amount" fill="var(--sage-600)" radius={[2, 2, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        )}
      </div>
    </div>
  );
}
