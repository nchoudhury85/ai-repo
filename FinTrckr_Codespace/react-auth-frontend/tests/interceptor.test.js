import http from "node:http";
import assert from "node:assert/strict";
import { test, beforeAll, afterAll } from "vitest";

import { apiClient } from "../src/api/client.js";
import { dashboardClient } from "../src/api/dashboardClient.js";
import {
  setAccessToken,
  getAccessToken,
  isAuthenticated,
  clearAccessToken,
} from "../src/api/tokenStore.js";

const PORT = 18443;
let state;
function reset(overrides = {}) {
  clearAccessToken();
  state = { refreshCalls: 0, refreshMode: "ok", protectedMode: "token", refreshDelayMs: 25, protectedCalls: 0, ...overrides };
}

const server = http.createServer((req, res) => {
  const json = (status, body) => {
    res.writeHead(status, { "Content-Type": "application/json" });
    res.end(JSON.stringify(body ?? {}));
  };

  if (req.method === "POST" && req.url === "/api/auth/refresh") {
    state.refreshCalls += 1;
    setTimeout(() => {
      if (state.refreshMode === "ok") return json(200, { accessToken: "fresh-token", email: "a@b.c", name: "A" });
      if (state.refreshMode === "401") return json(401, { message: "Session expired. Please log in again." });
      return json(500, { message: "boom" });
    }, state.refreshDelayMs);
    return;
  }

  if (req.method === "POST" && req.url === "/api/auth/login") {
    return json(401, { message: "Invalid email or password" });
  }

  if (req.method === "GET" && req.url.startsWith("/api/auth/admin/users/lookup")) {
    state.protectedCalls += 1;
    return req.headers.authorization === "Bearer fresh-token" ? json(200, { id: "u2" }) : json(401, {});
  }

  if (req.method === "GET" && req.url === "/api/dashboard/protected") {
    state.protectedCalls += 1;
    if (state.protectedMode === "always401") return json(401, {});
    return req.headers.authorization === "Bearer fresh-token" || req.headers.authorization === "Bearer valid-token"
      ? json(200, { ok: true })
      : json(401, {});
  }

  json(404, {});
});

beforeAll(() => new Promise((resolve) => server.listen(PORT, "127.0.0.1", resolve)));
afterAll(() => new Promise((resolve) => server.close(resolve)));

async function status(promise) {
  try {
    const res = await promise;
    return res.status;
  } catch (err) {
    return err.response?.status ?? `network:${err.code}`;
  }
}

test("valid token: request succeeds with no refresh call", async () => {
  reset();
  setAccessToken("valid-token");
  assert.equal(await status(dashboardClient.get("/api/dashboard/protected")), 200);
  assert.equal(state.refreshCalls, 0);
  assert.equal(getAccessToken(), "valid-token");
});

test("expired token: 401 -> one silent refresh -> request replayed and succeeds", async () => {
  reset();
  setAccessToken("stale-token");
  assert.equal(await status(dashboardClient.get("/api/dashboard/protected")), 200);
  assert.equal(state.refreshCalls, 1);
  assert.equal(state.protectedCalls, 2, "original attempt + one replay");
  assert.equal(getAccessToken(), "fresh-token", "new token stored for later requests");
});

test("5 concurrent 401s share ONE refresh (rotation would break on a second)", async () => {
  reset();
  setAccessToken("stale-token");
  const statuses = await Promise.all(
    Array.from({ length: 5 }, () => status(dashboardClient.get("/api/dashboard/protected")))
  );
  assert.deepEqual(statuses, [200, 200, 200, 200, 200]);
  assert.equal(state.refreshCalls, 1);
});

test("refresh rejected with 401: original 401 surfaces and the session is cleared", async () => {
  reset({ refreshMode: "401" });
  setAccessToken("stale-token");
  assert.equal(await status(dashboardClient.get("/api/dashboard/protected")), 401);
  assert.equal(state.refreshCalls, 1);
  assert.equal(isAuthenticated(), false, "token cleared so RequireAuth sends them to /login");
});

test("refresh hits a 5xx: request fails but the person is NOT logged out", async () => {
  reset({ refreshMode: "500" });
  setAccessToken("stale-token");
  assert.equal(await status(dashboardClient.get("/api/dashboard/protected")), 401);
  assert.equal(isAuthenticated(), true, "transient server error must not end the session");
  assert.equal(getAccessToken(), "stale-token");
});

test("server keeps rejecting even a fresh token: exactly one replay, no refresh loop", async () => {
  reset({ protectedMode: "always401" });
  setAccessToken("stale-token");
  assert.equal(await status(dashboardClient.get("/api/dashboard/protected")), 401);
  assert.equal(state.refreshCalls, 1);
  assert.equal(state.protectedCalls, 2);
});

test("wrong-password login (401) never triggers a refresh and keeps any existing token", async () => {
  reset();
  setAccessToken("valid-token");
  assert.equal(await status(apiClient.post("/api/auth/login", { email: "x@y.z", password: "nope" })), 401);
  assert.equal(state.refreshCalls, 0);
  assert.equal(getAccessToken(), "valid-token");
});

test("a later refresh works after an earlier one finished (in-flight slot is released)", async () => {
  reset();
  setAccessToken("stale-token");
  assert.equal(await status(dashboardClient.get("/api/dashboard/protected")), 200);
  setAccessToken("stale-again");
  assert.equal(await status(dashboardClient.get("/api/dashboard/protected")), 200);
  assert.equal(state.refreshCalls, 2);
});


test("authenticated auth-service calls (admin API) DO refresh on 401 and replay", async () => {
  reset();
  setAccessToken("stale-token");
  const res = await apiClient.get("/api/auth/admin/users/lookup", { params: { email: "b@x.io" } });
  assert.equal(res.status, 200);
  assert.equal(state.refreshCalls, 1);
  assert.equal(getAccessToken(), "fresh-token");
});

test("verify-email / resend-verification 401s never trigger a refresh", async () => {
  reset();
  setAccessToken("valid-token");
  await status(apiClient.post("/api/auth/verify-email", { token: "x" }));
  await status(apiClient.post("/api/auth/resend-verification", { email: "x@y.z" }));
  assert.equal(state.refreshCalls, 0);
});
