export const dynamic = "force-dynamic";
/** Reports only whether the web server can reach its API. */
export async function GET() {
  const backend = process.env.NEXUS_API_URL ?? "http://127.0.0.1:4101";
  const ok = await fetch(backend + "/v1/analytics", { cache: "no-store", signal: AbortSignal.timeout(3000) })
    .then((r) => r.ok)
    .catch(() => false);
  return Response.json({ ok }, { status: ok ? 200 : 503 });
}
