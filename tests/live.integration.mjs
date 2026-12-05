import assert from "node:assert/strict";
import test from "node:test";
import { randomBytes, createCipheriv, createDecipheriv } from "node:crypto";
const base = process.env.NEXUS_TEST_URL ?? "http://localhost:4310";
const api = (name, opts) => fetch(base + "/api/" + name, opts);
test("HTTP replay, persistent inbox and eventually consistent analytics", async () => {
  const replies = await Promise.all(
    [1, 2, 3].map(() => api("replay", { method: "POST" })),
  );
  for (const r of replies) {
    assert.equal(r.status, 201);
    assert.equal((await r.json()).inserted, 0);
  }
  const inbox = await (await api("inbox")).json();
  assert.equal(inbox.mode, "demo");
  assert.equal(inbox.items.length, 7);
  for (let attempt = 0; attempt < 20; attempt++) {
    const m = await (await api("analytics")).json();
    if (m.total === 7) {
      assert.equal(m.lanes.priority, 4);
      return;
    }
    await new Promise((ok) => setTimeout(ok, 500));
  }
  assert.fail("Projection did not catch up");
});
test("encrypted pair round trip, isolation, payload restrictions and revocation", async () => {
  const open = await api("pair", { method: "POST" });
  assert.equal(open.status, 201);
  const { token } = await open.json();
  const headers = {
    authorization: "Bearer " + token,
    "content-type": "application/json",
  };
  try {
    assert.equal((await api("pair")).status, 404);
    assert.equal(
      (
        await api("pair", {
          headers: {
            authorization: "Bearer " + randomBytes(32).toString("hex"),
          },
        })
      ).status,
      404,
    );
    const key = randomBytes(32),
      iv = randomBytes(12);
    const c = createCipheriv("aes-256-gcm", key, iv);
    const plain = JSON.stringify({ v: 1, categories: { work: 2 } });
    const box = Buffer.concat([
      c.update(plain),
      c.final(),
      c.getAuthTag(),
    ]).toString("base64");
    const payload = { v: 1, iv: iv.toString("base64"), box };
    assert.equal(
      (
        await api("pair", {
          method: "PUT",
          headers,
          body: JSON.stringify({ ...payload, body: "private" }),
        })
      ).status,
      400,
    );
    assert.equal(
      (
        await api("pair", {
          method: "PUT",
          headers,
          body: JSON.stringify(payload),
        })
      ).status,
      200,
    );
    const { envelope } = await (await api("pair", { headers })).json();
    assert.deepEqual(envelope, payload);
    const buf = Buffer.from(envelope.box, "base64");
    const d = createDecipheriv("aes-256-gcm", key, iv);
    d.setAuthTag(buf.subarray(-16));
    assert.equal(
      Buffer.concat([d.update(buf.subarray(0, -16)), d.final()]).toString(),
      plain,
    );
  } finally {
    assert.equal(
      (await api("pair", { method: "DELETE", headers })).status,
      200,
    );
  }
  assert.equal((await api("pair", { headers })).status, 404);
});
test("demo upload rejects arbitrary notification content; Google is disconnected by default", async () => {
  assert.equal(
    (
      await api("replay", {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify({ body: "private" }),
      })
    ).status,
    400,
  );
  const config = await (await api("google/status")).json();
  assert.equal(config.email, undefined);
  assert.ok([403, 503].includes((await api("google/inbox")).status));
});
