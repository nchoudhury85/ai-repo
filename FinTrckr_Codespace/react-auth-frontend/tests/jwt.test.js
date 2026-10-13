import { describe, it, expect } from "vitest";
import { decodeJwtPayload } from "../src/api/jwt";

const b64 = (o) => Buffer.from(JSON.stringify(o)).toString("base64url");

describe("decodeJwtPayload", () => {
  it("reads role and email", () => {
    expect(decodeJwtPayload(`${b64({ alg: "RS256" })}.${b64({ role: "ROLE_ADMIN", email: "a@b.c" })}.sig`))
      .toMatchObject({ role: "ROLE_ADMIN", email: "a@b.c" });
  });
  it("returns null for garbage rather than throwing", () => {
    expect(decodeJwtPayload("not-a-jwt")).toBeNull();
    expect(decodeJwtPayload(null)).toBeNull();
  });
});
