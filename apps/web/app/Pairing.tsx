"use client";
import { categories } from "../../../packages/contracts/model";
import { Bars } from "./charts";
import type { Pairing } from "./usePairing";
import { Card } from "./ui";

export default function PairingCard({ pairing }: { pairing: Pairing }) {
  const { pair, status, failed, counts, pending, run } = pairing;
  return (
    <Card title="Device pairing">
      <p className="muted">
        Share category totals from your Android phone. This laptop holds the
        decryption key while the tab stays open.
      </p>
      {!pair ? (
        <button disabled={!!pending} onClick={() => run("pair")}>
          {pending === "pair" ? "Creating…" : "Create pairing code"}
        </button>
      ) : (
        <>
          <details>
            <summary>Show private pairing code</summary>
            <p className="muted">
              Paste into Android Settings on your own device. For USB localhost,
              enable the port bridge in the README.
            </p>
            <textarea aria-label="Private pairing code" readOnly value={JSON.stringify(pair)} />
          </details>
          <div className="actions">
            <button disabled={!!pending} onClick={() => run("read")}>
              {pending === "read" ? "Reading…" : "Read phone totals"}
            </button>
            <button className="ghost" disabled={!!pending} onClick={() => run("forget")}>
              Revoke pairing
            </button>
          </div>
        </>
      )}
      <p role="status" className={failed ? "note bad" : counts ? "note good" : "note"}>
        {status}
      </p>
      {counts && <Bars data={categories.map((c) => [c, counts[c]])} />}
    </Card>
  );
}
