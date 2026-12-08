"use client";
import { useState } from "react";
import type { DemoItem, Lane } from "../../../../packages/contracts/model";
import type { MailItem } from "../../lib/mail";
import { clock } from "../insights";
import { Card, Score } from "../ui";

export type GmailCounts = { messagesTotal: number; messagesUnread: number };
type Row = {
  id: string;
  sender: string;
  subject: string;
  time: string;
  detail: string;
  note: string;
  category: string;
  score: number;
  lane: Lane;
  folder: string;
  unread: boolean;
};

function when(at: string) {
  const date = new Date(at);
  return date.toDateString() === new Date().toDateString()
    ? date.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })
    : date.toLocaleDateString([], { day: "numeric", month: "short" });
}

export default function Mail({
  items,
  connected,
  counts,
  messages,
  failed,
  settings,
  retry,
}: {
  items: DemoItem[];
  connected: boolean;
  counts: GmailCounts | null;
  messages: MailItem[] | null;
  failed: boolean;
  settings: () => void;
  retry: () => void;
}) {
  const [folder, setFolder] = useState("Inbox");
  const [selected, setSelected] = useState("");
  const rows: Row[] = connected
    ? (messages ?? []).map((m) => ({
        ...m,
        time: when(m.at),
        detail: new Date(m.at).toLocaleString(),
        note: "NEXUS reads only the sender, subject and labels. Open Gmail to read the message.",
      }))
    : items
        .filter((x) => x.channel === "mail")
        .map((x) => ({
          id: x.id,
          sender: x.sender,
          subject: x.title,
          time: clock(x.at),
          detail: `${x.source} · ${clock(x.at)} UTC`,
          note: x.preview,
          category: x.category,
          score: x.score,
          lane: x.lane,
          folder: "Primary",
          unread: false,
        }));
  const folders = connected ? ["Inbox", "Priority", "Primary", "Updates", "Promotions"] : ["Inbox", "Priority"];
  const inside = (name: string) =>
    rows.filter((r) => name === "Inbox" || (name === "Priority" ? r.lane === "priority" : r.folder === name));
  const current = folders.includes(folder) ? folder : "Inbox";
  const shown = inside(current);
  const reading = shown.find((x) => x.id === selected) ?? shown[0];
  return (
    <>
      <Card className="banner">
        <div>
          <h2>Gmail</h2>
          <p className={failed ? "note bad" : "muted"}>
            {failed
              ? "Gmail unavailable. The access may have expired; reconnect in Settings."
              : counts
                ? `${counts.messagesUnread} unread · ${counts.messagesTotal} messages · showing the latest ${rows.length}`
                : connected
                  ? "Reading your inbox…"
                  : "Not connected. The sample mail below is invented."}
          </p>
        </div>
        {connected && !failed ? (
          <button className="ghost" onClick={retry}>
            Refresh
          </button>
        ) : (
          <button className="ghost" onClick={settings}>
            Account settings
          </button>
        )}
      </Card>
      <div className="mail">
        <Card className="folders">
          <p className="overline">{connected ? "GMAIL" : "SAMPLE MAIL"}</p>
          {folders.map((name) => (
            <button key={name} aria-pressed={current === name} onClick={() => setFolder(name)}>
              <span>{name}</span>
              <b>{inside(name).length}</b>
            </button>
          ))}
        </Card>
        <Card className="mail-list">
          {!shown.length && (
            <p className="muted">{connected && !messages && !failed ? "Loading…" : "This folder is empty."}</p>
          )}
          {shown.map((x) => (
            <button key={x.id} aria-pressed={reading?.id === x.id} onClick={() => setSelected(x.id)}>
              <span className="avatar">{x.sender.slice(0, 1).toUpperCase()}</span>
              <span className="signal-text">
                <strong>
                  {x.unread ? "● " : ""}
                  {x.sender}
                </strong>
                <small>{x.subject}</small>
              </span>
              <time>{x.time}</time>
            </button>
          ))}
        </Card>
        <Card className="reader">
          {reading ? (
            <>
              <Score value={reading.score} lane={reading.lane} />
              <h3>{reading.subject}</h3>
              <small>
                {reading.sender} · {reading.detail}
              </small>
              <p>{reading.note}</p>
              <span className="pill">{reading.category}</span>
              {connected && (
                <a className="open" href={"https://mail.google.com/mail/u/0/#inbox/" + reading.id} target="_blank" rel="noreferrer">
                  Open in Gmail
                </a>
              )}
            </>
          ) : (
            <p className="muted">Select a message.</p>
          )}
        </Card>
      </div>
    </>
  );
}
