import type { NextRequest, NextResponse } from "next/server";
import { EncryptJWT, jwtDecrypt, type JWTPayload } from "jose";

export function config() {
  const {
    GOOGLE_CLIENT_ID: id,
    GOOGLE_CLIENT_SECRET: secret,
    NEXUS_SESSION_KEY: key,
    NEXUS_ORIGIN: origin,
  } = process.env;
  if (!id || !secret || !key || !origin || !/^[0-9a-f]{64}$/i.test(key))
    return null;
  const url = new URL(origin);
  if (
    url.protocol !== "https:" &&
    !(
      url.protocol === "http:" &&
      ["localhost", "127.0.0.1"].includes(url.hostname)
    )
  )
    return null;
  return {
    id,
    secret,
    key: Buffer.from(key, "hex"),
    origin: url.origin,
    redirect: url.origin + "/api/google/callback",
  };
}
export type Config = NonNullable<ReturnType<typeof config>>;

export const signInRequired = () => process.env.NEXUS_REQUIRE_SIGN_IN === "true";
const allowList = () =>
  (process.env.NEXUS_ALLOWED_EMAILS ?? "")
    .split(",")
    .map((x) => x.trim().toLowerCase())
    .filter(Boolean);
/** An empty list admits nobody once sign-in is required. */
export function allowed(email: unknown) {
  const list = allowList();
  if (!list.length) return !signInRequired();
  return typeof email === "string" && list.includes(email.toLowerCase());
}

const cookiePath: Record<string, string> = {
  identity: "/api",
  gmail: "/api/google",
  flow: "/api/google",
};
export async function read(req: NextRequest, name: string, c: Config) {
  try {
    return (
      await jwtDecrypt(req.cookies.get(name)?.value ?? "", c.key, {
        audience: name,
      })
    ).payload;
  } catch {
    return null;
  }
}
export async function save(
  res: NextResponse,
  name: string,
  payload: JWTPayload,
  ttl: number,
  c: Config,
) {
  const value = ttl
    ? await new EncryptJWT(payload)
        .setProtectedHeader({ alg: "dir", enc: "A256GCM" })
        .setAudience(name)
        .setIssuedAt()
        .setExpirationTime(Math.floor(Date.now() / 1000) + ttl)
        .encrypt(c.key)
    : "";
  res.cookies.set(name, value, {
    httpOnly: true,
    secure: c.origin.startsWith("https:"),
    sameSite: "lax",
    path: cookiePath[name],
    maxAge: ttl,
  });
}
/** The signed-in identity, re-checked against the allow list on every request. */
export async function identity(req: NextRequest, c: Config) {
  const session = await read(req, "identity", c);
  return session && allowed(session.email) ? session : null;
}
/** Null when the request may proceed; otherwise the status to answer with. Fails closed. */
export async function refusal(req: NextRequest): Promise<401 | 503 | null> {
  if (!signInRequired()) return null;
  const c = config();
  if (!c || !allowList().length) return 503;
  return (await identity(req, c)) ? null : 401;
}
