import { useEffect, useState } from "react";
import { transactionClient } from "../api/transactionClient";
import { EXPENSE_CATEGORIES, capitalize } from "./categories";
import { formatCurrency } from "../dashboard/format";

export default function BudgetManager() {
  const [budgets, setBudgets] = useState([]);
  const [spendByCategory, setSpendByCategory] = useState({});
  const [category, setCategory] = useState(EXPENSE_CATEGORIES[0]);
  const [limit, setLimit] = useState("");
  const [error, setError] = useState(null);

  async function load() {
    const [budgetsRes, summaryRes] = await Promise.all([
      transactionClient.get("/api/transactions/budgets"),
      transactionClient.get("/api/transactions/summary"),
    ]);
    setBudgets(budgetsRes.data);
    const spendMap = {};
    summaryRes.data.spendingByCategory.forEach((c) => {
      spendMap[c.category] = Number(c.amount);
    });
    setSpendByCategory(spendMap);
  }

  useEffect(() => {
    load();
  }, []);

  async function handleSubmit(e) {
    e.preventDefault();
    setError(null);
    if (!limit || Number(limit) <= 0) {
      setError("Enter a limit greater than zero.");
      return;
    }
    try {
      await transactionClient.put("/api/transactions/budgets", { category, monthlyLimit: Number(limit) });
      setLimit("");
      load();
    } catch (err) {
      setError(err.response?.data?.message || "Couldn't save that limit.");
    }
  }

  async function handleDelete(id) {
    await transactionClient.delete(`/api/transactions/budgets/${id}`);
    load();
  }

  return (
    <div>
      {error && <div className="error-banner">{error}</div>}

      <form className="tracker-form" onSubmit={handleSubmit}>
        <div className="field">
          <label>Category</label>
          <select value={category} onChange={(e) => setCategory(e.target.value)}>
            {EXPENSE_CATEGORIES.map((c) => (
              <option key={c} value={c}>
                {capitalize(c)}
              </option>
            ))}
          </select>
        </div>
        <div className="field">
          <label>Monthly limit</label>
          <input type="number" min="0.01" step="0.01" value={limit} onChange={(e) => setLimit(e.target.value)} />
        </div>
        <button className="button-primary" type="submit">
          Set limit
        </button>
      </form>

      {budgets.length === 0 ? (
        <p className="dashboard-state-message">No spending limits set yet.</p>
      ) : (
        <div>
          {budgets.map((b) => {
            const spent = spendByCategory[b.category] || 0;
            const pct = Math.min(100, (spent / Number(b.monthlyLimit)) * 100);
            const exceeded = spent > Number(b.monthlyLimit);
            return (
              <div className="budget-row" key={b.id}>
                <div>
                  <strong>{capitalize(b.category)}</strong>
                  <div style={{ fontSize: 13, color: "var(--text-muted)", marginTop: 4 }}>
                    {formatCurrency(spent)} of {formatCurrency(b.monthlyLimit)} this month
                  </div>
                </div>
                <div className="budget-progress-track">
                  <div
                    className={`budget-progress-fill ${exceeded ? "exceeded" : ""}`}
                    style={{ width: `${pct}%` }}
                  />
                </div>
                <button onClick={() => handleDelete(b.id)} style={{ color: "var(--danger)", background: "none", border: "none", cursor: "pointer", fontSize: 13 }}>
                  Remove
                </button>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
