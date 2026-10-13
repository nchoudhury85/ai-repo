import "./jsdom-setup.mjs";
import http from "node:http";
import assert from "node:assert/strict";
import { act } from "react";
import { createRoot } from "react-dom/client";
import { MemoryRouter, Routes, Route, useLocation } from "react-router-dom";
import axios from "axios";

const P = "../src";
import { AuthProvider, useAuth } from "../src/auth/AuthContext.jsx";
import RequireAuth from "../src/auth/RequireAuth.jsx";
import RootRedirect from "../src/auth/RootRedirect.jsx";
import OAuth2RedirectHandler from "../src/auth/OAuth2RedirectHandler.jsx";
import { getAccessToken, clearAccessToken, isAuthenticated } from "../src/api/tokenStore.js";
import { dashboardClient } from "../src/api/dashboardClient.js";

const PORT = 18443;
const ORIGIN = "https://localhost:3000";
const MOCK_URL = `http://127.0.0.1:${PORT}`;
const jar = globalThis.__dom.cookieJar;

// ---------- mock backend: mimics the real services' CORS + cookie behaviour ----------
const b64 = (o) => Buffer.from(JSON.stringify(o)).toString("base64url");
const makeJwt = (claims) => `${b64({ alg: "HS256" })}.${b64(claims)}.sig`;

let S;
function resetServer() {
  S = { validCookies: new Set(), validTokens: new Set(), n: 0, refreshCalls: 0, logoutCalls: 0, loginCalls: 0 };
}
resetServer();

function issueAccessToken(role = "ROLE_USER") {
  S.n += 1;
  const t = makeJwt({ sub: "u1", email: "jane@example.com", role, type: "access", n: S.n });
  S.validTokens.add(t);
  return t;
}
function cookieValue(req) {
  const m = /(?:^|;\s*)refresh_token=([^;]*)/.exec(req.headers.cookie || "");
  return m ? m[1] : null;
}
function cors(req, res) {
  const origin = req.headers.origin;
  if (!origin) return;
  res.setHeader("Access-Control-Allow-Origin", origin);
  res.setHeader("Vary", "Origin");
  res.setHeader("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Authorization,Content-Type");
  // Auth Service: allowCredentials(true). Dashboard/Transaction: allowCredentials(false).
  if (req.url.startsWith("/api/auth/")) res.setHeader("Access-Control-Allow-Credentials", "true");
}

const server = http.createServer((req, res) => {
  cors(req, res);
  const json = (status, body, headers = {}) => {
    res.writeHead(status, { "Content-Type": "application/json", ...headers });
    res.end(status === 204 ? undefined : JSON.stringify(body ?? {}));
  };
  if (req.method === "OPTIONS") return json(204);

  if (req.method === "POST" && req.url === "/api/auth/login") {
    S.loginCalls += 1;
    const c = `rt${S.n + 100}`;
    S.validCookies.add(c);
    return json(200, { accessToken: issueAccessToken(), tokenType: "Bearer", email: "jane@example.com", name: "Jane" },
      { "Set-Cookie": `refresh_token=${c}; Path=/api/auth; HttpOnly; SameSite=Strict` });
  }
  if (req.method === "POST" && req.url === "/api/auth/refresh") {
    S.refreshCalls += 1;
    const c = cookieValue(req);
    if (!c || !S.validCookies.has(c)) return json(401, { message: "Session expired. Please log in again." });
    S.validCookies.delete(c); // rotation: each refresh token works exactly once
    const next = `rt${S.n + 100}`;
    S.validCookies.add(next);
    return json(200, { accessToken: issueAccessToken(), tokenType: "Bearer", email: "jane@example.com", name: "Jane" },
      { "Set-Cookie": `refresh_token=${next}; Path=/api/auth; HttpOnly; SameSite=Strict` });
  }
  if (req.method === "POST" && req.url === "/api/auth/logout") {
    S.logoutCalls += 1;
    const c = cookieValue(req);
    if (c) S.validCookies.delete(c);
    return json(204, null, { "Set-Cookie": "refresh_token=; Path=/api/auth; Max-Age=0; HttpOnly; SameSite=Strict" });
  }
  if (req.method === "GET" && req.url === "/api/dashboard/protected") {
    const tok = (req.headers.authorization || "").replace("Bearer ", "");
    return S.validTokens.has(tok) ? json(200, { ok: true }) : json(401, {});
  }
  json(404, {});
});
await new Promise((r) => server.listen(PORT, "127.0.0.1", r));

// ---------- helpers ----------
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
async function waitFor(cond, what, timeout = 3000) {
  const start = Date.now();
  for (;;) {
    if (cond()) return;
    if (Date.now() - start > timeout) throw new Error(`timed out waiting for: ${what}  [path=${nav.path} text=${JSON.stringify(text())} authed=${isAuthenticated()}]`);
    await act(async () => { await sleep(15); });
  }
}
function seedCookie(value) {
  jar.setCookieSync(`refresh_token=${value}; Path=/api/auth; HttpOnly`, `${MOCK_URL}/`);
  S.validCookies.add(value);
}
function jarCookie() {
  const found = jar.getCookiesSync(`${MOCK_URL}/api/auth/refresh`, { http: true }).find((c) => c.key === "refresh_token");
  return found ? found.value : null;
}
function clearJar() { jar.removeAllCookiesSync(); }

let loginRenders = 0;
const nav = { path: "" };
function Probe() { const l = useLocation(); nav.path = l.pathname + l.search; return null; }
function LoginStub() { loginRenders += 1; return <div>LOGIN PAGE</div>; }
function Who() { const { user, isAdmin } = useAuth(); return <div>SECRET:{user?.email ?? "?"}:{String(isAdmin)}</div>; }

const text = () => document.getElementById("root").textContent;
let root;
async function mount(entry) {
  loginRenders = 0;
  const el = document.getElementById("root");
  root = createRoot(el);
  await act(async () => {
    root.render(
      <AuthProvider>
        <MemoryRouter initialEntries={[entry]}>
          <Probe />
          <Routes>
            <Route path="/" element={<RootRedirect />} />
            <Route path="/login" element={<LoginStub />} />
            <Route path="/protected" element={<RequireAuth><Who /></RequireAuth>} />
            <Route path="/dashboard" element={<RequireAuth><Who /></RequireAuth>} />
            <Route path="/oauth2/redirect" element={<OAuth2RedirectHandler />} />
          </Routes>
        </MemoryRouter>
      </AuthProvider>
    );
  });
}
async function unmount() { await act(async () => root.unmount()); }
function freshState() { resetServer(); clearJar(); clearAccessToken(); }

const results = [];
async function test(name, fn) {
  freshState();
  try { await fn(); results.push(true); console.log(`PASS  ${name}`); }
  catch (e) { results.push(false); console.log(`FAIL  ${name}\n      ${e.message}`); }
  finally { try { await unmount(); } catch {} }
}

// ---------- tests ----------
await test("harness sanity: a credentialed request to the dashboard origin is blocked by CORS (proves CORS is really enforced)", async () => {
  let blocked = false;
  try { await axios.get(`${MOCK_URL}/api/dashboard/protected`, { withCredentials: true }); } catch (e) { blocked = !e.response; }
  assert.ok(blocked, "expected a network/CORS failure; harness would not catch a bad withCredentials setting otherwise");
});

await test("hard refresh on a protected page with a valid cookie: never bounces to /login, lands signed in", async () => {
  seedCookie("seed");
  await mount("/protected");
  assert.match(text(), /Loading/, "shows a loading state while restoring the session");
  await waitFor(() => /SECRET/.test(text()), "protected content");
  assert.equal(loginRenders, 0, "login page must never flash");
  assert.match(text(), /SECRET:jane@example.com:false/);
  assert.equal(S.refreshCalls, 1);
  assert.notEqual(jarCookie(), "seed", "cookie rotated by the refresh response");
  assert.ok(jarCookie(), "new cookie stored (withCredentials on the auth client works)");
});

await test("no session (no cookie): ends on /login after exactly one refresh attempt", async () => {
  await mount("/protected");
  await waitFor(() => /LOGIN PAGE/.test(text()), "login page");
  assert.equal(S.refreshCalls, 1);
  assert.equal(isAuthenticated(), false);
});

await test("expired/revoked cookie: ends on /login", async () => {
  jar.setCookieSync("refresh_token=ghost; Path=/api/auth; HttpOnly", `${MOCK_URL}/`);
  await mount("/protected");
  await waitFor(() => /LOGIN PAGE/.test(text()), "login page");
  assert.equal(isAuthenticated(), false);
});

await test("'/' with a valid cookie goes to /dashboard, not the login form", async () => {
  seedCookie("seed");
  await mount("/");
  await waitFor(() => /SECRET/.test(text()), "dashboard");
  assert.equal(nav.path, "/dashboard");
  assert.equal(loginRenders, 0);
});

await test("'/' with no session goes to /login", async () => {
  await mount("/");
  await waitFor(() => /LOGIN PAGE/.test(text()), "login page");
  assert.equal(nav.path, "/login");
});

await test("OAuth2 redirect with ONLY access_token: signs in, strips the token from the URL, skips a pointless refresh", async () => {
  const t = issueAccessToken("ROLE_ADMIN");
  await mount(`/oauth2/redirect?access_token=${t}`);
  await waitFor(() => /SECRET/.test(text()), "dashboard after oauth");
  assert.equal(nav.path, "/dashboard", "token no longer in the URL");
  assert.match(text(), /SECRET:jane@example.com:true/, "email + admin role read from the token claims");
  assert.equal(getAccessToken(), t);
  assert.equal(S.refreshCalls, 0);
});

await test("OAuth2 redirect tolerates a stale refresh_token param (ignored, never stored)", async () => {
  const t = issueAccessToken();
  await mount(`/oauth2/redirect?access_token=${t}&refresh_token=LEAKED`);
  await waitFor(() => /SECRET/.test(text()), "dashboard after oauth");
  assert.equal(nav.path, "/dashboard");
  assert.equal(getAccessToken(), t);
});

await test("OAuth2 redirect with ?error shows the failure and returns to /login", async () => {
  await mount("/oauth2/redirect?error=access_denied");
  assert.match(text(), /Couldn't complete sign-in/);
  assert.equal(isAuthenticated(), false);
  await waitFor(() => /LOGIN PAGE/.test(text()), "redirect to login", 4000);
});

await test("OAuth2 redirect with no params at all fails safely", async () => {
  await mount("/oauth2/redirect");
  assert.match(text(), /Couldn't complete sign-in/);
  assert.equal(isAuthenticated(), false);
});

await test("login stores the refresh cookie; logout revokes it server-side and a reload can no longer restore the session", async () => {
  let api;
  function Grab() { api = useAuth(); return null; }
  const el = document.getElementById("root");
  root = createRoot(el);
  await act(async () => { root.render(<AuthProvider><Grab /></AuthProvider>); });
  await waitFor(() => api && !api.initializing, "initial restore check");

  await act(async () => { await api.login({ email: "jane@example.com", password: "pw" }); });
  assert.ok(isAuthenticated());
  assert.ok(jarCookie(), "Set-Cookie from the cross-origin login response was stored (withCredentials)");

  await act(async () => { await api.logout(); });
  assert.equal(S.logoutCalls, 1);
  assert.equal(isAuthenticated(), false);
  assert.equal(jarCookie(), null, "cookie cleared by the logout response");
  assert.equal(S.validCookies.size, 0, "refresh token revoked on the server");

  await unmount();
  await mount("/protected"); // simulates a page reload after logout
  await waitFor(() => /LOGIN PAGE/.test(text()), "login page after reload");
  assert.equal(isAuthenticated(), false);
});

await test("access token expires mid-session: dashboard call refreshes via the cookie and succeeds", async () => {
  seedCookie("seed");
  await mount("/protected");
  await waitFor(() => /SECRET/.test(text()), "restored session");
  S.validTokens.clear(); // server-side expiry of the current access token
  const res = await dashboardClient.get("/api/dashboard/protected");
  assert.equal(res.status, 200);
  assert.equal(S.refreshCalls, 2, "one at startup, one silent refresh on the 401");
});

server.close();
const failed = results.filter((ok) => !ok).length;
console.log(`\n${results.length - failed}/${results.length} passed`);
process.exit(failed ? 1 : 0);
