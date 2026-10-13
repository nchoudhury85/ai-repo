import { useEffect, useState } from "react";
import { transactionClient } from "../api/transactionClient";
import { formatCurrency } from "../dashboard/format";

export default function OverviewKpis({ refreshKey }) {
  const [overview, setOverview] = useState(null);

  useEffect(() => {
    let cancelled = false;
    transactionClient.get("/api/transactions/overview").then((res) => {
      if (!cancelled) setOverview(res.data);
    });
    return () => {
      cancelled = true;
    };
  }, [refreshKey]);

  if (!overview) return null;

  return (
    <div className="kpi-row">
      <div className="kpi-card">
        <p className="kpi-label">Total income</p>
        <p className="kpi-value">{formatCurrency(overview.totalIncome)}</p>
      </div>
      <div className="kpi-card">
        <p className="kpi-label">Total expenditure</p>
        <p className="kpi-value">{formatCurrency(overview.totalExpense)}</p>
      </div>
      <div className="kpi-card">
        <p className="kpi-label">Remaining balance</p>
        <p className="kpi-value">{formatCurrency(overview.balance)}</p>
      </div>
    </div>
  );
}
