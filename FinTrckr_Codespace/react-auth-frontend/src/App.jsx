import { BrowserRouter, Routes, Route } from "react-router-dom";
import { AuthProvider } from "./auth/AuthContext";
import RootRedirect from "./auth/RootRedirect";
import LoginPage from "./auth/LoginPage";
import RegisterPage from "./auth/RegisterPage";
import VerifyEmailPage from "./auth/VerifyEmailPage";
import OAuth2RedirectHandler from "./auth/OAuth2RedirectHandler";
import RequireAuth from "./auth/RequireAuth";
import DashboardRouter from "./dashboard/DashboardRouter";
import TrackerPage from "./tracker/TrackerPage";

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<RootRedirect />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/verify-email" element={<VerifyEmailPage />} />
          <Route path="/oauth2/redirect" element={<OAuth2RedirectHandler />} />
          <Route
            path="/dashboard"
            element={
              <RequireAuth>
                <DashboardRouter />
              </RequireAuth>
            }
          />
          <Route
            path="/tracker"
            element={
              <RequireAuth>
                <TrackerPage />
              </RequireAuth>
            }
          />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
