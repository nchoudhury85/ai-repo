import { useState } from "react";
import DashboardTopbar from "../dashboard/DashboardTopbar";
import OverviewKpis from "./OverviewKpis";
import AddTransactionForm from "./AddTransactionForm";
import TransactionList from "./TransactionList";
import MonthlySummary from "./MonthlySummary";
import BudgetManager from "./BudgetManager";
import "../auth/auth.css";
import "../dashboard/dashboard.css";
import "./tracker.css";

const TABS = [
  { key: "add", label: "Add transaction" },
  { key: "transactions", label: "Transactions" },
  { key: "summary", label: "Monthly summary" },
  { key: "budgets", label: "Budgets" },
];

export default function TrackerPage() {
  const [activeTab, setActiveTab] = useState("add");
  // Bumping this forces OverviewKpis and TransactionList to refetch after any add/edit/delete,
  // without wiring a global store just for this.
  const [refreshKey, setRefreshKey] = useState(0);
  const bump = () => setRefreshKey((k) => k + 1);

  return (
    <div className="dashboard-shell">
      <DashboardTopbar />
      <div className="dashboard-body">
        <h1 className="dashboard-heading">Your finances</h1>
        <p className="dashboard-lede">Where your money comes from, where it goes, and what's left.</p>

        <OverviewKpis refreshKey={refreshKey} />

        <div className="tracker-tabs">
          {TABS.map((tab) => (
            <button
              key={tab.key}
              className={activeTab === tab.key ? "active" : ""}
              onClick={() => setActiveTab(tab.key)}
            >
              {tab.label}
            </button>
          ))}
        </div>

        {activeTab === "add" && <AddTransactionForm onAdded={bump} />}
        {activeTab === "transactions" && <TransactionList refreshKey={refreshKey} onChanged={bump} />}
        {activeTab === "summary" && <MonthlySummary />}
        {activeTab === "budgets" && <BudgetManager />}
      </div>
    </div>
  );
}
