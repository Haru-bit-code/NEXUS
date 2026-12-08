import { NextRequest, NextResponse } from "next/server";
import { refusal } from "../../../lib/auth";
export const dynamic = "force-dynamic";
type Context = { params: Promise<{ service: string }> };
async function forward(req: NextRequest, ctx: Context) {
  const { service } = await ctx.params;
  const backend = process.env.NEXUS_API_URL ?? "http://127.0.0.1:4101";
  const paths: Record<string, [string, string[]]> = {
    inbox: [backend + "/v1/inbox", ["GET"]],
    briefing: [backend + "/v1/briefing", ["GET"]],
    analytics: [backend + "/v1/analytics", ["GET"]],
    pair: [backend + "/v1/pair", ["GET", "POST", "PUT", "DELETE"]],
    replay: [backend + "/v1/demo/replay", ["POST"]],
  };
  if (!Object.hasOwn(paths, service) || !paths[service][1].includes(req.method))
    return new Response(null, { status: 404 });
  const origin = req.headers.get("origin");
  if (origin && new URL(origin).host !== req.headers.get("host"))
    return new Response(null, { status: 403 });
  // The phone holds a pairing capability and no browser session; creating one needs sign-in.
  if (!(service === "pair" && req.method !== "POST")) {
    const status = await refusal(req);
    if (status)
      return NextResponse.json(
        { error: status === 401 ? "Sign in required" : "Sign-in is not configured" },
        { status, headers: { "cache-control": "no-store" } },
      );
  }
  try {
    const headers: Record<string, string> = {
      "content-type": "application/json",
    };
    const auth = req.headers.get("authorization");
    if (service === "pair" && auth) headers.authorization = auth;
    const body = ["POST", "PUT"].includes(req.method)
      ? await req.text()
      : undefined;
    if (body && body.length > 4096) return new Response(null, { status: 413 });
    const res = await fetch(paths[service][0], {
      headers,
      method: req.method,
      body: body || undefined,
      cache: "no-store",
      signal: AbortSignal.timeout(5000),
    });
    return new Response(await res.text(), {
      status: res.status,
      headers: {
        "content-type": "application/json",
        "cache-control": "no-store",
      },
    });
  } catch {
    return NextResponse.json(
      { error: "Local service unavailable" },
      { status: 503 },
    );
  }
}
export { forward as GET, forward as POST, forward as PUT, forward as DELETE };
