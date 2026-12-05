"use client";
import { useState } from "react";
import { categories } from "../../../packages/contracts/model";

function bytes(s: string) {
  return Uint8Array.from(atob(s), (c) => c.charCodeAt(0));
}
type Pair = { token: string; key: string; url: string; v: 1 };
export default function Pairing() {
  const [pair, setPair] = useState<Pair | null>(null);
  const [status, setStatus] = useState("");
  const [counts, setCounts] = useState<Record<string, number> | null>(null);
  const [pending, setPending] = useState(false);
  async function run(action: "pair" | "read" | "forget") {
    setPending(true);
    try {
      if (action === "pair") {
        const key = btoa(
          String.fromCharCode(...crypto.getRandomValues(new Uint8Array(32))),
        );
        const res = await fetch("/api/pair", { method: "POST" });
        if (!res.ok) throw Error();
        const { token } = await res.json();
        setPair({ v: 1, url: location.origin + "/api/pair", key, token });
        setStatus("");
      } else if (pair) {
        const res = await fetch("/api/pair", {
          method: action === "read" ? "GET" : "DELETE",
          headers: { authorization: "Bearer " + pair.token },
          cache: "no-store",
        });
        if (res.status === 404) {
          setPair(null);
          setCounts(null);
          setStatus("Pairing expired. Create a new code.");
          return;
        }
        if (!res.ok) throw Error();
        if (action === "forget") {
          setPair(null);
          setCounts(null);
          setStatus("Laptop pairing revoked.");
          return;
        }
        const { envelope } = await res.json();
        if (!envelope) {
          setStatus("Waiting for the first phone review.");
          return;
        }
        const k = await crypto.subtle.importKey(
          "raw",
          bytes(pair.key),
          "AES-GCM",
          false,
          ["decrypt"],
        );
        const plain = await crypto.subtle.decrypt(
          { name: "AES-GCM", iv: bytes(envelope.iv) },
          k,
          bytes(envelope.box),
        );
        const obj = JSON.parse(new TextDecoder().decode(plain));
        if (
          obj.v !== 1 ||
          !obj.categories ||
          Object.keys(obj.categories).length !== categories.length ||
          !categories.every(
            (c) =>
              Number.isSafeInteger(obj.categories[c]) && obj.categories[c] >= 0,
          )
        )
          throw Error();
        setCounts(obj.categories);
        setStatus("Latest phone totals decrypted on this laptop.");
      }
    } catch {
      setStatus(
        "Could not complete pairing or read the snapshot. Check the local services.",
      );
    } finally {
      setPending(false);
    }
  }
  return (
    <article className="glass panel">
      <h2>Device pairing</h2>
      <p>
        Share category totals from Android. Your laptop holds the decryption key
        while this tab stays open.
      </p>
      {!pair ? (
        <button disabled={pending} onClick={() => run("pair")}>
          Create pairing code
        </button>
      ) : (
        <>
          <details>
            <summary>Show private pairing code</summary>
            <p>
              Paste into Android Settings on your own device. For USB localhost,
              enable the port bridge in the README.
            </p>
            <textarea
              aria-label="Private pairing code"
              readOnly
              value={JSON.stringify(pair)}
            />
          </details>
          <div className="actions">
            <button disabled={pending} onClick={() => run("read")}>
              Read phone totals
            </button>
            <button
              className="line"
              disabled={pending}
              onClick={() => run("forget")}
            >
              Revoke pairing
            </button>
          </div>
        </>
      )}
      <p role="status">{status}</p>
      {counts && (
        <dl>
          {categories.map((c) => (
            <div key={c}>
              <dt>{c}</dt>
              <dd>{counts[c]}</dd>
            </div>
          ))}
        </dl>
      )}
    </article>
  );
}
