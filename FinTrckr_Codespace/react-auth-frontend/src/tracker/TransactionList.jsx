import { useEffect, useState } from "react";
import { transactionClient } from "../api/transactionClient";
import { EXPENSE_CATEGORIES, INCOME_CATEGORIES, capitalize } from "./categories";
import { formatCurrency } from "../dashboard/format";

function EditRow({ item, onSave, onCancel }) {
  const [amount, setAmount] = useState(item.amount);
  const [date, setDate] = useState(item.date);
  const [party, setParty] = useState(item.type === "income" ? item.source : item.merchant);
  const [category, setCategory] = useState(item.category);
  const categories = item.type === "income" ? INCOME_CATEGORIES : EXPENSE_CATEGORIES;

  return (
    <tr>
      <td>
        <input type="date" value={date} onChange={(e) => setDate(e.target.value)} style={{ width: 130 }} />
      </td>
      <td>
        <span className={`type-pill ${item.type}`}>{item.type === "income" ? "Income" : "Expense"}</span>
      </td>
      <td>
        <input type="text" value={party} onChange={(e) => setParty(e.target.value)} style={{ width: 140 }} />
      </td>
      <td>
        <select value={category} onChange={(e) => setCategory(e.target.value)}>
          {categories.map((c) => (
            <option key={c} value={c}>
              {capitalize(c)}
            </option>
          ))}
        </select>
      </td>
      <td>
        <input
          type="number"
          min="0.01"
          step="0.01"
          value={amount}
          onChange={(e) => setAmount(e.target.value)}
          style={{ width: 90 }}
        />
      </td>
      <td className="row-actions">
        <button onClick={() => onSave({ amount: Number(amount), date, party, category })}>Save</button>
        <button onClick={onCancel}>Cancel</button>
      </td>
    </tr>
  );
}

export default function TransactionList({ refreshKey, onChanged }) {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [editingKey, setEditingKey] = useState(null);

  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");
  const [category, setCategory] = useState("");

  async function load() {
    setLoading(true);
    setError(null);
    try {
      const params = {};
      if (fromDate) params.from = fromDate;
      if (toDate) params.to = toDate;
      if (category) params.category = category;

      const [incomeRes, expenseRes] = await Promise.all([
        transactionClient.get("/api/transactions/income", { params }),
        transactionClient.get("/api/transactions/expenses", { params }),
      ]);

      const income = incomeRes.data.map((i) => ({ ...i, type: "income", key: `income-${i.id}` }));
      const expenses = expenseRes.data.map((e) => ({ ...e, type: "expense", key: `expense-${e.id}` }));

      const merged = [...income, ...expenses].sort((a, b) => (a.date < b.date ? 1 : -1));
      setItems(merged);
    } catch {
      setError("Couldn't load transactions.");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [refreshKey]);

  function applyFilters(e) {
    e.preventDefault();
    load();
  }

  function clearFilters() {
    setFromDate("");
    setToDate("");
    setCategory("");
    setTimeout(load, 0);
  }

  async function handleDelete(item) {
    const path =
      item.type === "income" ? `/api/transactions/income/${item.id}` : `/api/transactions/expenses/${item.id}`;
    await transactionClient.delete(path);
    setItems((prev) => prev.filter((i) => i.key !== item.key));
    onChanged?.();
  }

  async function handleSave(item, edited) {
    const isIncome = item.type === "income";
    const path = isIncome ? `/api/transactions/income/${item.id}` : `/api/transactions/expenses/${item.id}`;
    const body = isIncome
      ? { amount: edited.amount, date: edited.date, source: edited.party, category: edited.category }
      : { amount: edited.amount, date: edited.date, merchant: edited.party, category: edited.category };

    await transactionClient.put(path, body);
    setEditingKey(null);
    load();
    onChanged?.();
  }

  const allCategories = [...new Set([...EXPENSE_CATEGORIES, ...INCOME_CATEGORIES])];

  return (
    <div>
      <form className="filter-bar" onSubmit={applyFilters}>
        <div className="field">
          <label>From</label>
          <input type="date" value={fromDate} onChange={(e) => setFromDate(e.target.value)} />
        </div>
        <div className="field">
          <label>To</label>
          <input type="date" value={toDate} onChange={(e) => setToDate(e.target.value)} />
        </div>
        <div className="field">
          <label>Category</label>
          <select value={category} onChange={(e) => setCategory(e.target.value)}>
            <option value="">All categories</option>
            {allCategories.map((c) => (
              <option key={c} value={c}>
                {capitalize(c)}
              </option>
            ))}
          </select>
        </div>
        <button type="submit">Apply</button>
        <button type="button" onClick={clearFilters}>
          Clear
        </button>
      </form>

      {error && <p className="dashboard-state-message error">{error}</p>}
      {loading && <p className="dashboard-state-message">Loading…</p>}

      {!loading && !error && (
        <table className="tracker-table">
          <thead>
            <tr>
              <th>Date</th>
              <th>Type</th>
              <th>Source / Merchant</th>
              <th>Category</th>
              <th>Amount</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            {items.length === 0 && (
              <tr>
                <td colSpan={6} className="dashboard-state-message">
                  No transactions match these filters.
                </td>
              </tr>
            )}

            {items.map((item) =>
              editingKey === item.key ? (
                <EditRow
                  key={item.key}
                  item={item}
                  onCancel={() => setEditingKey(null)}
                  onSave={(edited) => handleSave(item, edited)}
                />
              ) : (
                <tr key={item.key}>
                  <td>{item.date}</td>
                  <td>
                    <span className={`type-pill ${item.type}`}>{item.type === "income" ? "Income" : "Expense"}</span>
                  </td>
                  <td>{item.type === "income" ? item.source : item.merchant}</td>
                  <td>{capitalize(item.category)}</td>
                  <td>{formatCurrency(item.amount)}</td>
                  <td className="row-actions">
                    <button onClick={() => setEditingKey(item.key)}>Edit</button>
                    <button className="danger" onClick={() => handleDelete(item)}>
                      Delete
                    </button>
                  </td>
                </tr>
              )
            )}
          </tbody>
        </table>
      )}
    </div>
  );
}
