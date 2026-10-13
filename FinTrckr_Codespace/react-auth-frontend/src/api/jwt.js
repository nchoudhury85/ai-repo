// Minimal, dependency-free JWT payload decoder. We only ever read claims that were already
// verified server-side (role, sub, email) for UI branching — this is NOT re-validating the
// token's signature, so it must never be trusted for anything security-sensitive. Every
// dashboard endpoint re-checks the real token server-side regardless of what this returns.
export function decodeJwtPayload(token) {
  try {
    const payload = token.split(".")[1];
    const base64 = payload.replace(/-/g, "+").replace(/_/g, "/");
    const json = decodeURIComponent(
      atob(base64)
        .split("")
        .map((c) => "%" + c.charCodeAt(0).toString(16).padStart(2, "0"))
        .join("")
    );
    return JSON.parse(json);
  } catch {
    return null;
  }
}
