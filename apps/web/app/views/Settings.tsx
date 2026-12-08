import type { Snapshot } from "../../../../packages/contracts/model";
import type { Pairing } from "../usePairing";
import PairingCard from "../Pairing";
import { Card, Tabs } from "../ui";

export const sections = ["General", "Routing", "Accounts", "AI", "Sync"] as const;
export type Section = (typeof sections)[number];
export type Account = { configured: boolean; required?: boolean; email?: string; mail?: boolean };

function GoogleButton({ action, title, ghost }: { action: string; title: string; ghost?: boolean }) {
  return (
    <form method="post" action={"/api/google/" + action}>
      <button className={ghost ? "ghost" : ""}>{title}</button>
    </form>
  );
}

export default function Settings({
  section,
  setSection,
  account,
  pairing,
  inbox,
  motion,
  setMotion,
  replay,
  replaying,
  result,
}: {
  section: Section;
  setSection: (s: Section) => void;
  account: Account | null;
  pairing: Pairing;
  inbox: Snapshot | null;
  motion: boolean;
  setMotion: (on: boolean) => void;
  replay: () => void;
  replaying: boolean;
  result: { ok: boolean; text: string } | null;
}) {
  return (
    <>
      <div className="toolbar">
        <Tabs label="Settings section" options={sections} value={section} choose={setSection} />
      </div>
      {section === "General" && (
        <Card title="Appearance">
          <label className="switch">
            <span>
              <strong>Moving background</strong>
              <small>Turn off to save power. Your system’s reduced-motion setting also stops it.</small>
            </span>
            <input type="checkbox" role="switch" checked={motion} onChange={(e) => setMotion(e.target.checked)} />
          </label>
          <p className="muted">
            Search with <kbd>⌘</kbd>/<kbd>Ctrl</kbd> <kbd>K</kbd>. Archived alerts are remembered in this browser only.
          </p>
        </Card>
      )}
      {section === "Routing" && (
        <>
          <Card title="Lanes">
            <dl className="plain">
              <div>
                <dt>Priority</dt>
                <dd>score 80–100</dd>
              </div>
              <div>
                <dt>Grouped</dt>
                <dd>score 50–79</dd>
              </div>
              <div>
                <dt>Quiet</dt>
                <dd>below 50</dd>
              </div>
            </dl>
            <p className="muted">
              Per-app routing and personal priorities are set on each phone, under Android Settings.
            </p>
          </Card>
          <Card title="Router and worker history">
            <p className="muted">Replay the seven sample inputs to check duplicate handling.</p>
            <button disabled={replaying} onClick={replay}>
              {replaying ? "Replaying…" : "Replay sample batch"}
            </button>
            {result && (
              <p role="status" className={result.ok ? "note good" : "note bad"}>
                {result.text}
              </p>
            )}
            <ul className="runs">
              {inbox?.runs?.length ? (
                inbox.runs.map((run, i) => (
                  <li key={i}>
                    <time>{new Date(run.at).toLocaleString()}</time>
                    <span className={run.status === "delivered" ? "pill good" : "pill warn"}>{run.status}</span>
                    <b>{run.delivered} events</b>
                  </li>
                ))
              ) : (
                <li>No runs recorded.</li>
              )}
            </ul>
          </Card>
        </>
      )}
      {section === "Accounts" && (
        <Card title="Google account">
          {!account?.configured ? (
            <p className="muted">Disconnected. Google credentials are not configured in this local workspace.</p>
          ) : account.email ? (
            <>
              <p>{account.email}</p>
              <div className="actions">
                <GoogleButton action="logout" title="Sign out" ghost />
                {account.mail ? (
                  <GoogleButton action="disconnect" title="Disconnect Gmail" ghost />
                ) : (
                  <GoogleButton action="connect" title="Connect read-only Gmail" />
                )}
              </div>
            </>
          ) : (
            <GoogleButton action="login" title="Sign in with Google" />
          )}
          <p className="muted">
            Gmail has its own consent step. Read-only access shows inbox counts and ranks the sender and subject of
            recent mail. <a href="/privacy">Privacy</a>
          </p>
        </Card>
      )}
      {section === "AI" && (
        <Card title="Classification">
          <dl className="plain">
            <div>
              <dt>Method</dt>
              <dd>Keyword rules, then a small offline model</dd>
            </div>
            <div>
              <dt>Where it runs</dt>
              <dd>Local API for samples; on the phone for real alerts</dd>
            </div>
            <div>
              <dt>Learning</dt>
              <dd>Per-sender counts, on the phone only</dd>
            </div>
          </dl>
          <p className="muted">No external AI service is called. The sample model is trained on invented text.</p>
        </Card>
      )}
      {section === "Sync" && <PairingCard pairing={pairing} />}
    </>
  );
}
