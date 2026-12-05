import { NextRequest, NextResponse } from "next/server";
import {
  createRemoteJWKSet,
  jwtVerify,
  EncryptJWT,
  jwtDecrypt,
  type JWTPayload,
} from "jose";
import { randomBytes, createHash } from "node:crypto";
const jwks = createRemoteJWKSet(
  new URL("https://www.googleapis.com/oauth2/v3/certs"),
);
const readScope = "https://www.googleapis.com/auth/gmail.readonly";
type Context = { params: Promise<{ action: string }> };
function config() {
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
type Config = NonNullable<ReturnType<typeof config>>;
async function read(req: NextRequest, name: string, c: Config) {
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
async function save(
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
    path: "/api/google",
    maxAge: ttl,
  });
}
async function handle(req: NextRequest, ctx: Context) {
  const { action } = await ctx.params;
  const json = (value: unknown, status = 200) =>
    NextResponse.json(value, {
      status,
      headers: { "cache-control": "no-store" },
    });
  const c = config();
  if (!c)
    return action === "status"
      ? json({ configured: false })
      : json({ error: "Google is not configured" }, 503);
  const session = await read(req, "identity", c);
  const gmail = await read(req, "gmail", c);
  if (action === "status" && req.method === "GET")
    return json({
      configured: true,
      email: session?.email,
      mail: !!session && gmail?.sub === session.sub,
    });
  if (req.method === "POST" && req.headers.get("origin") !== c.origin)
    return json({ error: "Origin mismatch" }, 403);
  const home = (view: string) =>
    NextResponse.redirect(c.origin + "/#" + view, 303);
  if (req.method === "POST" && ["logout", "disconnect"].includes(action)) {
    const res = home("Settings");
    await save(res, "gmail", {}, 0, c);
    await save(res, "flow", {}, 0, c);
    if (action === "logout") await save(res, "identity", {}, 0, c);
    return res;
  }
  if (req.method === "POST" && (action === "login" || action === "connect")) {
    if (action === "connect" && !session)
      return json({ error: "Sign in first" }, 401);
    const state = randomBytes(32).toString("hex"),
      nonce = randomBytes(24).toString("hex"),
      verifier = randomBytes(32).toString("base64url");
    const params = new URLSearchParams({
      client_id: c.id,
      redirect_uri: c.redirect,
      response_type: "code",
      state,
      nonce,
      scope: action === "login" ? "openid email" : "openid email " + readScope,
      code_challenge_method: "S256",
      code_challenge: createHash("sha256").update(verifier).digest("base64url"),
      prompt: action === "login" ? "select_account" : "consent",
    });
    if (action === "connect") params.set("login_hint", String(session?.email));
    const res = NextResponse.redirect(
      "https://accounts.google.com/o/oauth2/v2/auth?" + params,
      303,
    );
    await save(
      res,
      "flow",
      { state, nonce, verifier, action, sub: session?.sub },
      600,
      c,
    );
    return res;
  }
  if (action === "callback" && req.method === "GET") {
    const flow = await read(req, "flow", c);
    const code = req.nextUrl.searchParams.get("code");
    if (!flow || !code || flow.state !== req.nextUrl.searchParams.get("state"))
      return json({ error: "Consent expired or declined" }, 400);
    const response = await fetch("https://oauth2.googleapis.com/token", {
      method: "POST",
      body: new URLSearchParams({
        code,
        client_id: c.id,
        client_secret: c.secret,
        redirect_uri: c.redirect,
        grant_type: "authorization_code",
        code_verifier: String(flow.verifier),
      }),
      cache: "no-store",
      signal: AbortSignal.timeout(8000),
    });
    if (!response.ok) return json({ error: "Authorization failed" }, 401);
    const tokens = await response.json();
    const { payload } = await jwtVerify(tokens.id_token, jwks, {
      issuer: ["accounts.google.com", "https://accounts.google.com"],
      audience: c.id,
    });
    if (
      payload.nonce !== flow.nonce ||
      payload.email_verified !== true ||
      !payload.sub
    )
      return json({ error: "Identity mismatch" }, 401);
    const res = home(flow.action === "connect" ? "Mail" : "Settings");
    await save(res, "flow", {}, 0, c);
    if (flow.action === "connect") {
      if (
        !session ||
        session.sub !== flow.sub ||
        session.sub !== payload.sub ||
        !String(tokens.scope).split(" ").includes(readScope)
      )
        return json(
          { error: "Grant read access using the signed-in account" },
          403,
        );
      await save(
        res,
        "gmail",
        { sub: payload.sub, token: tokens.access_token },
        Math.min(3500, Number(tokens.expires_in)),
        c,
      );
    } else {
      await save(res, "gmail", {}, 0, c);
      await save(
        res,
        "identity",
        { sub: payload.sub, email: payload.email },
        3600,
        c,
      );
    }
    return res;
  }
  if (
    action === "inbox" &&
    req.method === "GET" &&
    session &&
    gmail &&
    gmail.sub === session.sub
  ) {
    const res = await fetch(
      "https://gmail.googleapis.com/gmail/v1/users/me/labels/INBOX?fields=messagesTotal,messagesUnread,threadsTotal,threadsUnread",
      {
        headers: { Authorization: "Bearer " + gmail.token },
        cache: "no-store",
        signal: AbortSignal.timeout(5000),
      },
    );
    if (!res.ok)
      return json({ error: "Reconnect Gmail in Settings" }, res.status);
    return json(await res.json());
  }
  return json({ error: "Unavailable" }, 403);
}
async function route(req: NextRequest, ctx: Context) {
  try {
    return await handle(req, ctx);
  } catch {
    return NextResponse.json(
      { error: "Connection failed. Retry in Settings." },
      { status: 502 },
    );
  }
}
export { route as GET, route as POST };
