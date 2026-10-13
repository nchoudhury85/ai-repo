import { useAuth } from "../auth/AuthContext";
import AdminDashboardPage from "./AdminDashboardPage";
import UserDashboardPage from "./UserDashboardPage";

// This split is a UX convenience, not the security boundary — the real enforcement is
// server-side (@PreAuthorize on the Dashboard service). Even if someone forced this
// component to render the admin view, the admin API call would still 403 for a non-admin
// token.
export default function DashboardRouter() {
  const { isAdmin } = useAuth();
  return isAdmin ? <AdminDashboardPage /> : <UserDashboardPage />;
}
