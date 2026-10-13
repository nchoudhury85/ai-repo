import { useState } from "react";
import { transactionClient } from "../api/transactionClient";
import { EXPENSE_CATEGORIES, INCOME_CATEGORIES, capitalize } from "./categories";

const today = () => new Date().toISOString().slice(0, 10);

export default function AddTransactionForm({ onAdded }) {
  const [type, setType] = useState("expense");
  const [amount, setAmount] = useState("");
  const [date, setDate] = useState(today());
  const [party, setParty] = useState(""); // "source" for income, "merchant" for expense
  const [category, setCategory] = useState(EXPENSE_CATEGORIES[0]);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState(null);

  const categories = type === "income" ? INCOME_CATEGORIES : EXPENSE_CATEGORIES;

  function switchType(next) {
    setType(next);
    setCategory(next === "income" ? INCOME_CATEGORIES[0] : EXPENSE_CATEGORIES[0]);
    setError(null);
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setError(null);

    if (!amount || Number(amount) <= 0 || !party.trim()) {
      setError("Fill in an amount and a " + (type === "income" ? "source" : "merchant") + ".");
      return;
    }

    const path = type === "income" ? "/api/transactions/income" : "/api/transactions/expenses";
    const body =
      type === "income"
        ? { amount: Number(amount), date, source: party, category }
        : { amount: Number(amount), date, merchant: party, category };

    setSubmitting(true);
    try {
      await transactionClient.post(path, body);
      setAmount("");
      setParty("");
      setDate(today());
      onAdded?.();
    } catch (err) {
      setError(err.response?.data?.message || "Couldn't save that entry.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div>
      <div className="type-toggle">
        <button
          type="button"
          className={type === "income" ? "active-income" : ""}
          onClick={() => switchType("income")}
        >
          Income
        </button>
        <button
          type="button"
          className={type === "expense" ? "active-expense" : ""}
          onClick={() => switchType("expense")}
        >
          Expense
        </button>
      </div>

      {error && <div className="error-banner">{error}</div>}

      <form className="tracker-form" onSubmit={handleSubmit}>
        <div className="field">
          <label>Amount</label>
          <input type="number" min="0.01" step="0.01" value={amount} onChange={(e) => setAmount(e.target.value)} />
        </div>

        <div className="field">
          <label>Date</label>
          <input type="date" value={date} max={today()} onChange={(e) => setDate(e.target.value)} />
        </div>

        <div className="field">
          <label>{type === "income" ? "Source" : "Merchant"}</label>
          <input
            type="text"
            placeholder={type === "income" ? "e.g. Acme Inc." : "e.g. Whole Foods"}
            value={party}
            onChange={(e) => setParty(e.target.value)}
          />
        </div>

        <div className="field">
          <label>Category</label>
          <select value={category} onChange={(e) => setCategory(e.target.value)}>
            {categories.map((c) => (
              <option key={c} value={c}>
                {capitalize(c)}
              </option>
            ))}
          </select>
        </div>

        <button className="button-primary" type="submit" disabled={submitting}>
          {submitting ? "Saving…" : type === "income" ? "Add income" : "Add expense"}
        </button>
      </form>
    </div>
  );
}
