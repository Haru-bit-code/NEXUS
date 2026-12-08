// Starts its own API and a web server with sign-in required, and checks that it fails closed. Needs a built app.
import assert from "node:assert/strict";
import { spawn } from "node:child_process";
import { createRequire } from "node:module";
import test, { after, before } from "node:test";
import { mkdtempSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

const require = createRequire(new URL("../apps/web/package.json", import.meta.url));
const { EncryptJWT } = require("jose");
const port = 4399,
  base = `http://127.0.0.1:${port}`,
  key = "ab".repeat(32);
const apiPort = 4398,
  data = mkdtempSync(join(tmpdir(), "nexus-auth-"));
let api;
before(async () => {
  api = spawn(
    new URL("../.venv/bin/python", import.meta.url).pathname,
    ["-m", "uvicorn", "backend.nexus.main:app", "--host", "127.0.0.1", "--port", String(apiPort)],
    { cwd: new URL("..", import.meta.url), env: { ...process.env, NEXUS_DATA_DIR: data, DATABASE_URL: "" }, stdio: "ignore" },
  );
  for (let i = 0; i < 150; i++) {
    if (await fetch(`http://127.0.0.1:${apiPort}/v1/inbox`).then((r) => r.ok, () => false)) return;
    await new Promise((ok) => setTimeout(ok, 100));
  }
  throw Error("API did not start");
});
after(() => {
  api.kill();
  rmSync(data, { recursive: true, force: true });
});
const env = {
  ...process.env,
  NEXUS_API_URL: `http://127.0.0.1:${apiPort}`,
  NEXUS_REQUIRE_SIGN_IN: "true",
  NEXUS_ALLOWED_EMAILS: "Allowed@example.test",
  NEXUS_SESSION_KEY: key,
  NEXUS_ORIGIN: base,
  GOOGLE_CLIENT_ID: "test-client",
  GOOGLE_CLIENT_SECRET: "test-secret",
};

async function serve(overrides, run) {
  const child = spawn(
    process.execPath,
    [require.resolve("next/dist/bin/next"), "start", "-H", "127.0.0.1", "-p", String(port)],
    { cwd: new URL("../apps/web", import.meta.url), env: { ...env, ...overrides }, stdio: "ignore" },
  );
  try {
    for (let i = 0; i < 100; i++) {
      if (await fetch(base + "/api/google/status").then((r) => r.ok, () => false)) break;
      await new Promise((ok) => setTimeout(ok, 100));
    }
    await run();
  } finally {
    child.kill();
    await new Promise((ok) => child.once("exit", ok));
  }
}
const seal = async (name, payload) =>
  name +
  "=" +
  (await new EncryptJWT(payload)
    .setProtectedHeader({ alg: "dir", enc: "A256GCM" })
    .setAudience(name)
    .setIssuedAt()
    .setExpirationTime("5m")
    .encrypt(Buffer.from(key, "hex")));
const cookie = (email) => seal("identity", { sub: "1", email });
const status = async (path, init) => (await fetch(base + path, init)).status;

test("sign-in required: only allowed sessions reach data", async () => {
  await serve({}, async () => {
    for (const path of ["/api/inbox", "/api/analytics", "/api/briefing"]) assert.equal(await status(path), 401);
    assert.equal(await status("/api/replay", { method: "POST" }), 401);
    assert.equal(await status("/api/pair", { method: "POST" }), 401);
    // A phone with a capability is judged by the mailbox, not by a browser session.
    assert.equal(await status("/api/pair", { headers: { authorization: "Bearer " + "0".repeat(64) } }), 404);
    const good = { cookie: await cookie("allowed@example.test") };
    assert.equal(await status("/api/inbox", { headers: good }), 200);
    assert.equal(await status("/api/inbox", { headers: { cookie: await cookie("other@example.test") } }), 401);
    assert.equal(await status("/api/inbox", { headers: { cookie: "identity=forged" } }), 401);
    assert.equal(await status("/api/google/messages", { headers: good }), 403);
    const login = await fetch(base + "/api/google/login", { method: "POST", headers: { origin: base }, redirect: "manual" });
    assert.equal(login.status, 303);
    const target = new URL(login.headers.get("location"));
    assert.equal(target.host, "accounts.google.com");
    assert.equal(target.searchParams.get("code_challenge_method"), "S256");
    assert.equal(await status("/api/google/login", { method: "POST", headers: { origin: "https://evil.example" } }), 403);
    const page = await fetch(base + "/privacy");
    assert.equal(page.status, 200);
    assert.equal(page.headers.get("x-frame-options"), "DENY");
    assert.match(page.headers.get("content-security-policy"), /frame-ancestors 'none'/);
  });
});

test("sign-in required but unconfigured or with nobody allowed: closed", async () => {
  await serve({ NEXUS_ALLOWED_EMAILS: "" }, async () => assert.equal(await status("/api/inbox"), 503));
  await serve({ GOOGLE_CLIENT_ID: "" }, async () => {
    assert.equal(await status("/api/inbox"), 503);
    assert.deepEqual(await (await fetch(base + "/api/google/status")).json(), { configured: false, required: true });
  });
});

test("Gmail list: ranked, foldered, codes hidden and long numbers masked", async () => {
  const preload = new URL("fake-google.cjs", import.meta.url).pathname;
  await serve({ NODE_OPTIONS: "--require " + preload }, async () => {
    const headers = {
      cookie: (await cookie("allowed@example.test")) + "; " + (await seal("gmail", { sub: "1", token: "fake" })),
    };
    const res = await fetch(base + "/api/google/messages", { headers });
    assert.equal(res.status, 200);
    const { messages } = await res.json();
    assert.deepEqual(messages.map((m) => m.folder), ["Primary", "Promotions", "Updates", "Updates"]);
    assert.deepEqual(messages.map((m) => m.lane), ["priority", "quiet", "quiet", "priority"]);
    assert.ok(!JSON.stringify(messages).includes("482913"));
    assert.ok(!JSON.stringify(messages).includes("123456789"));
    const other = { cookie: (await cookie("allowed@example.test")) + "; " + (await seal("gmail", { sub: "2", token: "fake" })) };
    assert.equal(await status("/api/google/messages", { headers: other }), 403);
  });
});
