"use client";
import { useCallback, useEffect, useState } from "react";
import type {
  DemoItem,
  Metrics,
  Snapshot,
} from "../../../packages/contracts/model";
import { categories } from "../../../packages/contracts/model";
import { Icon, Mark } from "./Icon";
import Pairing from "./Pairing";

const tabs = ["Home", "Alerts", "Mail", "Analytics", "Settings"] as const;
type Tab = (typeof tabs)[number];
type Account = { configured: boolean; email?: string; mail?: boolean };
function StreamArt() {
  return (
    <svg
      className="stream-art"
      aria-hidden="true"
      viewBox="0 0 580 290"
      preserveAspectRatio="none"
    >
      <defs>
        <linearGradient
          id="wave"
          x1="0"
          y1="0"
          x2="1"
          y2="1"
          gradientUnits="objectBoundingBox"
        >
          <stop stopColor="#ebf1ed" stopOpacity=".9" />
          <stop offset=".55" stopColor="#81938a" />
          <stop offset="1" stopColor="#b9cabe" />
        </linearGradient>
      </defs>
      <g className="waves">
        {Array.from({ length: 62 }, (_, i) => (
          <path
            key={i}
            d={`M ${-80 + i * 2},${225 + i * 1.5} C 90,${55 + i * 3} 165,${345 - i * 2} 280,${152 - i * 1.1} S 390,${-38 + i * 2.9} 640,${90 + i * 1.9}`}
            fill="none"
            stroke="url(#wave)"
            strokeWidth={i % 6 === 0 ? 1.6 : 0.72}
          />
        ))}
      </g>
    </svg>
  );
}
function Feed({ items }: { items: DemoItem[] }) {
  const threads = new Map<string, DemoItem[]>();
  for (const item of items)
    threads.set(item.thread, [...(threads.get(item.thread) ?? []), item]);
  return (
    <div className="feed">
      {threads.size === 0 && <p>No signals match this view.</p>}
      {[...threads.entries()].map(([id, rows]) => {
        const x = rows[0];
        const highest = rows.reduce(
          (best, row) => (row.score > best.score ? row : best),
          x,
        );
        return (
          <details className="signal" key={id}>
            <summary>
              <span className="glyph">
                <Icon name={x.channel === "sms" ? "sms" : x.category} />
              </span>
              <span className="signal-text">
                <small>
                  {x.sender} <i>·</i>{" "}
                  {x.channel === "notification"
                    ? "Alert"
                    : x.channel.toUpperCase()}
                </small>
                <strong>
                  {x.title}
                  {rows.length > 1 && <small> · {rows.length} messages</small>}
                </strong>
              </span>
              <span
                title="Highest score in this conversation"
                className={"score " + highest.lane}
              >
                {highest.score} <span>/ 100</span>
              </span>
              <span className="chevron">⌄</span>
            </summary>
            <div className="messages">
              {rows.map((m) => (
                <div key={m.id}>
                  <b>{m.title}</b>
                  <p>{m.preview}</p>
                  <small>
                    {m.category} · {m.lane} · {m.at.slice(11, 16)} UTC
                  </small>
                </div>
              ))}
            </div>
          </details>
        );
      })}
    </div>
  );
}
function AccountPanel({ account }: { account: Account | null }) {
  const button = (action: string, title: string) => (
    <form method="post" action={"/api/google/" + action}>
      <button>{title}</button>
    </form>
  );
  return (
    <article className="glass panel">
      <h2>Google account</h2>
      {!account?.configured ? (
        <p>
          Disconnected. Google credentials are unconfigured in this local
          workspace.
        </p>
      ) : account.email ? (
        <>
          <p>{account.email}</p>
          <div className="actions">
            {button("logout", "Sign out")}
            {account.mail
              ? button("disconnect", "Disconnect Gmail")
              : button("connect", "Connect read-only Gmail")}
          </div>
        </>
      ) : (
        button("login", "Sign in with Google")
      )}
      <p className="muted">
        Gmail has its own consent step. Connecting it enables inbox counts.
      </p>
    </article>
  );
}
export default function Page() {
  const [tab, setTab] = useState<Tab>("Home"),
    [filter, setFilter] = useState("All"),
    [query, setQuery] = useState("");
  const [inbox, setInbox] = useState<Snapshot | null>(null),
    [metrics, setMetrics] = useState<Metrics | null>(null);
  const [account, setAccount] = useState<Account | null>(null),
    [mail, setMail] = useState<{
      messagesTotal: number;
      messagesUnread: number;
    } | null>(null);
  const [error, setError] = useState(""),
    [metricError, setMetricError] = useState(false),
    [notice, setNotice] = useState(""),
    [busy, setBusy] = useState(false);
  const refresh = useCallback(async () => {
    const [a, b] = await Promise.allSettled(
      ["/api/inbox", "/api/analytics"].map(async (url) => {
        const res = await fetch(url, { cache: "no-store" });
        if (!res.ok) throw Error();
        return res.json();
      }),
    );
    if (a.status === "fulfilled") {
      setInbox(a.value);
      setError("");
    } else setError("Inbox unavailable. Check the local API and retry.");
    if (b.status === "fulfilled") {
      setMetrics(b.value);
      setMetricError(false);
    } else setMetricError(true);
  }, []);
  useEffect(() => {
    void refresh();
    const timer = setInterval(refresh, 15000);
    return () => clearInterval(timer);
  }, [refresh]);
  useEffect(() => {
    const hash = () => {
      const name = location.hash.slice(1);
      setTab(tabs.find((x) => x === name) ?? "Home");
    };
    hash();
    window.addEventListener("hashchange", hash);
    return () => window.removeEventListener("hashchange", hash);
  }, []);
  useEffect(() => {
    fetch("/api/google/status")
      .then((r) => r.json())
      .then(setAccount)
      .catch(() => setAccount(null));
  }, []);
  useEffect(() => {
    if (tab === "Mail" && account?.mail)
      fetch("/api/google/inbox")
        .then((r) => {
          if (!r.ok) throw Error();
          return r.json();
        })
        .then(setMail)
        .catch(() => setNotice("Gmail unavailable. Reconnect in Settings."));
  }, [tab, account]);
  const items = inbox?.items ?? [];
  const priority = items.filter((x) => x.lane === "priority");
  const nav = (next: Tab) => {
    location.hash = next;
    setTab(next);
    setNotice("");
  };
  async function replay() {
    setBusy(true);
    try {
      const r = await fetch("/api/replay", { method: "POST" });
      if (!r.ok) throw Error();
      const a = await r.json();
      setNotice(
        a.inserted +
          " new signals · " +
          (a.replayed - a.inserted) +
          " duplicates skipped",
      );
      await refresh();
    } catch {
      setNotice("Replay failed. Check the local API.");
    } finally {
      setBusy(false);
    }
  }
  const filtered = items.filter(
    (x) =>
      (filter === "All" ||
        (filter === "SMS"
          ? x.channel === "sms"
          : x.lane === filter.toLowerCase())) &&
      [x.title, x.sender, x.category]
        .join(" ")
        .toLowerCase()
        .includes(query.toLowerCase()),
  );
  const alertLink = () => {
    setFilter("Priority");
    setQuery("");
    nav("Alerts");
  };
  return (
    <div className="shell">
      <aside>
        <a className="brand" href="#Home">
          <Mark />
          NEXUS
        </a>
        <nav aria-label="Main navigation">
          {tabs.map((t) => (
            <a
              key={t}
              href={"#" + t}
              className={tab === t ? "active" : ""}
              aria-current={tab === t ? "page" : undefined}
            >
              <Icon name={t} />
              <span>{t}</span>
            </a>
          ))}
        </nav>
        <div className="rail-foot">
          <span className="status-dot" /> Local workspace
        </div>
      </aside>
      <main>
        <header>
          <span>
            Workspace <i>/</i> <b>{tab}</b>
          </span>
          <span className="badge">
            <span className="status-dot" />{" "}
            {tab === "Settings"
              ? "Local settings"
              : tab === "Mail" && account?.mail
                ? "Gmail connected"
                : "Mock data"}
          </span>
        </header>
        <div className="title">
          <div>
            <div className="overline">COMMUNICATION HUB</div>
            <h1>
              {tab === "Home"
                ? "Signal overview"
                : tab === "Alerts"
                  ? "Alerts inbox"
                  : tab}
            </h1>
          </div>
        </div>
        {error && (
          <div role="alert" className="glass panel">
            {error} <button onClick={refresh}>Retry</button>
          </div>
        )}
        {tab === "Home" && (
          <>
            <section className="overview">
              <article className="hero">
                <StreamArt />
                <div className="hero-copy">
                  <span className="overline">PRIORITY BRIEFING</span>
                  <h2>
                    {inbox ? priority.length : "…"} signals
                    <br />
                    need attention.
                  </h2>
                  <button onClick={alertLink}>
                    Review priority <span>↗</span>
                  </button>
                </div>
              </article>
              <article className="glass panel summary-card">
                <div className="panel-head">
                  <h2>Routing mix</h2>
                  <Icon name="Analytics" />
                </div>
                <p>Decisions by priority band</p>
                <div className="mix">
                  {(["priority", "grouped", "quiet"] as const).map((l) => (
                    <span
                      key={l}
                      className={l}
                      style={{ flex: items.filter((x) => x.lane === l).length }}
                    />
                  ))}
                </div>
                {(["priority", "grouped", "quiet"] as const).map((l) => (
                  <div className="legend" key={l}>
                    <span className={"dot " + l} />
                    <span>{l}</span>
                    <b>
                      {inbox ? items.filter((x) => x.lane === l).length : "—"}
                    </b>
                  </div>
                ))}
              </article>
            </section>
            <section className="glass panel">
              <div className="panel-head">
                <h2>Recent signals</h2>
                <button
                  className="text-btn"
                  onClick={() => {
                    setFilter("All");
                    nav("Alerts");
                  }}
                >
                  View all ↗
                </button>
              </div>
              {inbox ? (
                <Feed items={items.slice(0, 4)} />
              ) : (
                <p>Loading the local inbox…</p>
              )}
            </section>
          </>
        )}
        {tab === "Alerts" && (
          <section className="glass panel">
            <div className="tools">
              <div className="chips">
                {["All", "Priority", "Grouped", "Quiet", "SMS"].map((f) => (
                  <button
                    className={filter === f ? "selected" : ""}
                    key={f}
                    onClick={() => setFilter(f)}
                  >
                    {f}
                  </button>
                ))}
              </div>
              <input
                type="search"
                aria-label="Search alerts"
                placeholder="Search alerts"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
              />
            </div>
            <Feed items={filtered} />
          </section>
        )}
        {tab === "Mail" && (
          <>
            <section className="glass panel">
              <h2>Gmail inbox</h2>
              {mail ? (
                <p>
                  {mail.messagesUnread} unread · {mail.messagesTotal} messages
                </p>
              ) : (
                <p>
                  {account?.mail
                    ? "Fetching inbox counts…"
                    : "Disconnected. Connect read-only Gmail in Settings."}
                </p>
              )}
            </section>
            <section className="glass panel">
              <h2>Sample mail</h2>
              <Feed items={items.filter((x) => x.channel === "mail")} />
            </section>
          </>
        )}
        {tab === "Analytics" && (
          <>
            <section className="glass panel">
              <div className="panel-head">
                <h2>Category distribution</h2>
                <span>{metrics?.total ?? "—"} processed</span>
              </div>
              {metricError && (
                <p role="alert">Analytics service unavailable.</p>
              )}
              {categories.map((c) => (
                <div className="bar-row" key={c}>
                  <span>{c}</span>
                  <meter
                    min={0}
                    max={Math.max(1, metrics?.total ?? 0)}
                    value={metrics?.categories[c] ?? 0}
                  />
                  <b>{metrics?.categories[c] ?? 0}</b>
                </div>
              ))}
            </section>
            <section className="glass panel">
              <h2>Router history</h2>
              <p>{inbox?.pending ?? "—"} events waiting for analytics</p>
              <Feed items={items} />
            </section>
          </>
        )}
        <div hidden={tab !== "Settings"}>
          <div className="settings-grid">
            <AccountPanel account={account} />
            <Pairing />
          </div>
          <article className="glass panel">
            <h2>Router & worker history</h2>
            <p>
              Replay the seven synthetic inputs to verify duplicate handling.
              Android records review runs under Settings on the phone.
            </p>
            <button disabled={busy} onClick={replay}>
              Replay sample batch
            </button>
            <div className="worker-runs">
              {inbox?.runs?.map((run, i) => (
                <div className="legend" key={i}>
                  <time>{new Date(run.at).toLocaleTimeString()}</time>
                  <span>{run.status}</span>
                  <b>{run.delivered} events</b>
                </div>
              ))}
            </div>
          </article>
        </div>
        <p role="status">{notice}</p>
      </main>
    </div>
  );
}
