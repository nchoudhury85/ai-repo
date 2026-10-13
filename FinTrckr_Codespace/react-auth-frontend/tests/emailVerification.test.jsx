// @vitest-environment jsdom
import { StrictMode } from "react";
import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { render, screen, cleanup, waitFor, fireEvent } from "@testing-library/react";
import { MemoryRouter, Routes, Route } from "react-router-dom";

const post = vi.fn();
const get = vi.fn();
const put = vi.fn();
vi.mock("../src/api/client", () => ({
  apiClient: { post: (...a) => post(...a), get: (...a) => get(...a), put: (...a) => put(...a) },
  API_BASE_URL: "http://x",
}));

const authApi = { register: vi.fn(), login: vi.fn() };
vi.mock("../src/auth/AuthContext", () => ({ useAuth: () => authApi }));
vi.mock("../src/auth/GoogleAuthButton", () => ({ default: () => null }));

import VerifyEmailPage from "../src/auth/VerifyEmailPage";
import RegisterPage from "../src/auth/RegisterPage";
import LoginPage from "../src/auth/LoginPage";
import AdminUsersPanel from "../src/dashboard/AdminUsersPanel";

beforeEach(() => {
  post.mockReset(); get.mockReset(); put.mockReset();
  authApi.register.mockReset(); authApi.login.mockReset();
});
afterEach(cleanup);

const at = (path, ui) => render(<MemoryRouter initialEntries={[path]}>{ui}</MemoryRouter>);

describe("VerifyEmailPage", () => {
  it("POSTs the token exactly once (even under StrictMode's double effect) and shows success", async () => {
    post.mockResolvedValue({ data: { status: "VERIFIED" } });
    render(
      <StrictMode>
        <MemoryRouter initialEntries={["/verify-email?token=abc123"]}>
          <Routes><Route path="/verify-email" element={<VerifyEmailPage />} /><Route path="/login" element={<div>login</div>} /></Routes>
        </MemoryRouter>
      </StrictMode>
    );
    await screen.findByText("Email verified");
    expect(post).toHaveBeenCalledTimes(1);
    expect(post).toHaveBeenCalledWith("/api/auth/verify-email", { token: "abc123" });
  });

  it("shows the server's message for an invalid/expired link", async () => {
    post.mockRejectedValue({ response: { data: { message: "This verification link is invalid or has expired." } } });
    at("/verify-email?token=bad", <Routes><Route path="/verify-email" element={<VerifyEmailPage />} /></Routes>);
    await screen.findByText("Link not valid");
    expect(screen.getByText(/invalid or has expired/)).toBeTruthy();
  });

  it("with no token never calls the API", async () => {
    at("/verify-email", <Routes><Route path="/verify-email" element={<VerifyEmailPage />} /></Routes>);
    await screen.findByText("Link not valid");
    expect(post).not.toHaveBeenCalled();
  });
});

describe("RegisterPage", () => {
  it("after registering shows 'check your email' and does NOT go to the dashboard", async () => {
    authApi.register.mockResolvedValue({ status: "VERIFICATION_REQUIRED" });
    at("/register", <Routes>
      <Route path="/register" element={<RegisterPage />} />
      <Route path="/dashboard" element={<div>DASHBOARD</div>} />
    </Routes>);
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Jane" } });
    fireEvent.change(screen.getByLabelText("Email"), { target: { value: "jane@example.com" } });
    fireEvent.change(screen.getByLabelText("Password"), { target: { value: "longenough1" } });
    fireEvent.click(screen.getByRole("button", { name: "Create account" }));
    await screen.findByText("Check your email");
    expect(screen.getByText("jane@example.com")).toBeTruthy();
    expect(screen.queryByText("DASHBOARD")).toBeNull();
  });
});

describe("LoginPage", () => {
  async function submitLogin() {
    fireEvent.change(screen.getByLabelText("Email"), { target: { value: "jane@example.com" } });
    fireEvent.change(screen.getByLabelText("Password"), { target: { value: "pw" } });
    fireEvent.click(screen.getByRole("button", { name: "Log in" }));
  }

  it("offers 'resend' only when the server says EMAIL_NOT_VERIFIED, and resend posts the email", async () => {
    authApi.login.mockRejectedValue({ response: { status: 403, data: { code: "EMAIL_NOT_VERIFIED", message: "Please verify your email address before logging in." } } });
    post.mockResolvedValue({ data: {} });
    at("/login", <LoginPage />);
    await submitLogin();
    const btn = await screen.findByRole("button", { name: "Resend verification email" });
    fireEvent.click(btn);
    await screen.findByText(/new link is on its way/);
    expect(post).toHaveBeenCalledWith("/api/auth/resend-verification", { email: "jane@example.com" });
  });

  it("a plain wrong-password 401 does not show the resend button", async () => {
    authApi.login.mockRejectedValue({ response: { status: 401, data: { message: "Invalid email or password" } } });
    at("/login", <LoginPage />);
    await submitLogin();
    await screen.findByText("Invalid email or password");
    expect(screen.queryByRole("button", { name: "Resend verification email" })).toBeNull();
  });
});

describe("AdminUsersPanel", () => {
  it("looks a user up, promotes them, and surfaces server refusals", async () => {
    get.mockResolvedValue({ data: { id: "u2", email: "bob@example.com", role: "ROLE_USER", emailVerified: true } });
    put.mockResolvedValueOnce({ data: { id: "u2", role: "ROLE_ADMIN" } });
    render(<AdminUsersPanel />);
    fireEvent.change(screen.getByLabelText("User email"), { target: { value: "bob@example.com" } });
    fireEvent.click(screen.getByRole("button", { name: "Find" }));
    fireEvent.click(await screen.findByRole("button", { name: "Make admin" }));
    await screen.findByText(/Role updated to ROLE_ADMIN/);
    expect(put).toHaveBeenCalledWith("/api/auth/admin/users/u2/role", { role: "ROLE_ADMIN" });

    put.mockRejectedValueOnce({ response: { data: { message: "Cannot demote the last remaining admin." } } });
    fireEvent.click(await screen.findByRole("button", { name: "Remove admin" }));
    await screen.findByText("Cannot demote the last remaining admin.");
  });

  it("disables promotion for an unverified user", async () => {
    get.mockResolvedValue({ data: { id: "u3", email: "c@example.com", role: "ROLE_USER", emailVerified: false } });
    render(<AdminUsersPanel />);
    fireEvent.change(screen.getByLabelText("User email"), { target: { value: "c@example.com" } });
    fireEvent.click(screen.getByRole("button", { name: "Find" }));
    const btn = await screen.findByRole("button", { name: "Make admin" });
    expect(btn.disabled).toBe(true);
  });
});
