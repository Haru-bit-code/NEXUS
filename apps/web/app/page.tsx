"use client";
import { useCallback, useEffect, useRef, useState } from "react";
import type { Metrics, Snapshot } from "../../../packages/contracts/model";
import { Icon, Mark } from "./Icon";
import { important, threads } from "./insights";
import { usePairing } from "./usePairing";
import Alerts, { type AlertView } from "./views/Alerts";
import Analytics from "./views/Analytics";
import Home, { type Check } from "./views/Home";
import Mail, { type GmailCounts } from "./views/Mail";
import Settings, { type Account, type Section } from "./views/Settings";
import SignIn from "./views/SignIn";
import type { MailItem } from "../lib/mail";

const problems: Record<string, string> = {
  cancelled: "Google sign-in was cancelled or timed out. Try again.",
  failed: "Google sign-in failed. Try again.",
  denied: "That Google account is not on this server's allowed list.",
  gmail: "Gmail access was not granted for the signed-in account.",
};
const tabs = ["Home", "Alerts", "Mail", "Analytics", "Settings"] as const;
type Tab = (typeof tabs)[number];

function stored<T>(key: string, fallback: T): T {
  try {
    const value = localStorage.getItem(key);
    return value === null ? fallback : (JSON.parse(value) as T);
  } catch {
    return fallback;
  }
}
function keep(key: string, value: unknown) {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch {
    /* private windows may refuse storage; the setting then lasts for this visit */
  }
}

export default function Page() {
  const [tab, setTab] = useState<Tab>("Home");
  const [view, setView] = useState<AlertView>("All");
  const [section, setSection] = useState<Section>("General");
  const [query, setQuery] = useState("");
  const [inbox, setInbox] = useState<Snapshot | null>(null);
  const [metrics, setMetrics] = useState<Metrics | null>(null);
  const [inboxError, setInboxError] = useState(false);
  const [metricError, setMetricError] = useState(false);
  const [updated, setUpdated] = useState("");
  const [account, setAccount] = useState<Account | null>(null);
  const [mail, setMail] = useState<GmailCounts | null>(null);
  const [mailError, setMailError] = useState(false);
  const [messages, setMessages] = useState<MailItem[] | null>(null);
  const [mailRound, setMailRound] = useState(0);
  const [problem, setProblem] = useState("");
  const [result, setResult] = useState<{ ok: boolean; text: string } | null>(null);
  const [replaying, setReplaying] = useState(false);
  const [archived, setArchived] = useState<string[]>([]);
  const [motion, setMotion] = useState(true);
  const [greeting, setGreeting] = useState("Welcome");
  const search = useRef<HTMLInputElement>(null);
  const pairing = usePairing();

  const refresh = useCallback(async () => {
    const [a, b] = await Promise.allSettled(
      ["/api/inbox", "/api/analytics"].map(async (url) => {
        const res = await fetch(url, { cache: "no-store" });
        if (res.status === 401) {
          setInbox(null);
          setAccount((x) => (x ? { ...x, email: undefined, mail: false } : x));
        }
        if (!res.ok) throw Error();
        return res.json();
      }),
    );
    if (a.status === "fulfilled") {
      setInbox(a.value);
      setUpdated(new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" }));
    }
    setInboxError(a.status !== "fulfilled");
    if (b.status === "fulfilled") setMetrics(b.value);
    setMetricError(b.status !== "fulfilled");
  }, []);
  useEffect(() => {
    void refresh();
    const timer = setInterval(refresh, 15000);
    return () => clearInterval(timer);
  }, [refresh]);
  useEffect(() => {
    const hash = () => setTab(tabs.find((x) => x === location.hash.slice(1)) ?? "Home");
    hash();
    window.addEventListener("hashchange", hash);
    return () => window.removeEventListener("hashchange", hash);
  }, []);
  useEffect(() => {
    const hour = new Date().getHours();
    setGreeting(hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening");
    setArchived(stored("nexus.archived", []));
    const signin = new URLSearchParams(location.search).get("signin");
    if (signin && Object.hasOwn(problems, signin)) setProblem(problems[signin]);
    setMotion(stored("nexus.motion", true));
    const key = (e: KeyboardEvent) => {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === "k") {
        e.preventDefault();
        search.current?.focus();
      }
    };
    window.addEventListener("keydown", key);
    return () => window.removeEventListener("keydown", key);
  }, []);
  useEffect(() => {
    fetch("/api/google/status")
      .then((r) => r.json())
      .then(setAccount)
      .catch(() => setAccount(null));
  }, []);
  useEffect(() => {
    if (tab !== "Mail" || !account?.mail) return;
    setMailError(false);
    const load = (url: string) =>
      fetch(url, { cache: "no-store" }).then((r) => {
        if (!r.ok) throw Error();
        return r.json();
      });
    Promise.all([load("/api/google/inbox"), load("/api/google/messages")])
      .then(([counts, list]) => {
        setMail(counts);
        setMessages(list.messages);
      })
      .catch(() => setMailError(true));
  }, [tab, account?.mail, mailRound]);

  const nav = (next: Tab) => {
    location.hash = next;
    setTab(next);
    window.scrollTo(0, 0);
  };
  const alerts = (next: AlertView, text = "") => {
    setView(next);
    setQuery(text);
    nav("Alerts");
  };
  const settings = (next: Section) => {
    setSection(next);
    nav("Settings");
  };
  const toggleArchive = (id: string) => {
    const next = archived.includes(id) ? archived.filter((x) => x !== id) : [...archived, id];
    setArchived(next);
    keep("nexus.archived", next);
  };
  async function replay() {
    setReplaying(true);
    setResult(null);
    try {
      const r = await fetch("/api/replay", { method: "POST" });
      if (!r.ok) throw Error();
      const a = await r.json();
      setResult({ ok: true, text: `${a.inserted} new signals · ${a.replayed - a.inserted} duplicates skipped` });
      await refresh();
    } catch {
      setResult({ ok: false, text: "Replay failed. Check the local API." });
    } finally {
      setReplaying(false);
    }
  }

  const items = inbox?.items ?? [];
  const waiting = threads(items.filter((x) => important(x) && !archived.includes(x.thread))).length;
  const last = inbox?.runs?.[0];
  const checks: Check[] = [
    { name: "Local API", ok: !inboxError && !!inbox, detail: inboxError ? "unreachable" : "online" },
    { name: "Analytics", ok: !metricError && !!metrics, detail: metricError ? "unreachable" : "online" },
    {
      name: "Router",
      ok: !!inbox && inbox.pending === 0 && last?.status !== "retry",
      detail: inbox ? (inbox.pending ? `${inbox.pending} queued` : (last?.status ?? "idle")) : "unknown",
    },
    { name: "Phone sync", ok: !!pairing.counts, detail: pairing.state.toLowerCase() },
  ];

  const backdrop = (
      <div className="liquid" aria-hidden="true">
        <i />
        <i />
        <svg viewBox="0 0 1200 600" preserveAspectRatio="none">
          {Array.from({ length: 14 }, (_, i) => (
            <path key={i} d={`M-100 ${430 + i * 9}C200 ${170 + i * 14} 420 ${640 - i * 8} 690 ${330 - i * 3}S1050 ${90 + i * 13} 1300 ${240 + i * 8}`} />
          ))}
        </svg>
      </div>
  );
  if (account?.required && !account.email)
    return (
      <div className={motion ? "" : "still"}>
        {backdrop}
        <SignIn configured={account.configured} problem={problem} />
      </div>
    );
  return (
    <div className={motion ? "app" : "app still"}>
      {backdrop}
      <aside>
        <a className="brand" href="#Home">
          <Mark />
          <span>
            NEXUS<small>AI Communication Hub</small>
          </span>
        </a>
        <nav aria-label="Main navigation">
          {tabs.map((t) => (
            <a key={t} href={"#" + t} aria-current={tab === t ? "page" : undefined}>
              <Icon name={t} />
              <span>{t}</span>
              {t === "Alerts" && waiting > 0 && <b aria-label={`${waiting} priority`}>{waiting}</b>}
            </a>
          ))}
        </nav>
        <div className="devices">
          <p className="overline">DEVICES &amp; SYNC</p>
          <button onClick={() => settings("Sync")}>
            <Icon name="phone" size={17} />
            <span>
              Android phone<small>{pairing.state}</small>
            </span>
          </button>
          <div>
            <Icon name="laptop" size={17} />
            <span>
              This browser<small>Current</small>
            </span>
          </div>
          <p className={inboxError ? "sync bad" : "sync"}>
            <i />
            {inboxError ? "Local API offline" : updated ? `Updated ${updated}` : "Connecting…"}
          </p>
        </div>
      </aside>
      <main>
        <header>
          <div>
            <h1>{tab === "Home" ? greeting : tab}</h1>
            <p>
              {tab === "Home" ? "Your notification workspace" : tab === "Settings" ? "This laptop" : tab === "Mail" && account?.mail ? "Your inbox" : "Sample data"}
              <span className="pill">{tab === "Mail" && account?.mail ? "Gmail connected" : "Mock data"}</span>
            </p>
          </div>
          <form
            className="search"
            role="search"
            onSubmit={(e) => {
              e.preventDefault();
              alerts("All", query);
            }}
          >
            <Icon name="search" size={17} />
            <input
              ref={search}
              type="search"
              aria-label="Search alerts"
              placeholder="Search alerts…"
              value={query}
              onChange={(e) => {
                setQuery(e.target.value);
                if (e.target.value && tab !== "Alerts") {
                  setView("All");
                  nav("Alerts");
                }
              }}
            />
            <kbd>⌘K</kbd>
          </form>
          <button className="round" aria-label={`${waiting} priority alerts`} onClick={() => alerts("Important")}>
            <Icon name="Alerts" />
            {waiting > 0 && <i />}
          </button>
          <button className="round me" aria-label="Account" onClick={() => settings("Accounts")}>
            {account?.email?.slice(0, 1).toUpperCase() ?? "N"}
          </button>
        </header>
        {inboxError && (
          <div role="alert" className="glass card banner">
            <p className="note bad">Inbox unavailable. Check the local API and retry.</p>
            <button onClick={refresh}>Retry</button>
          </div>
        )}
        {problem && (
          <div role="alert" className="glass card banner">
            <p className="note bad">{problem}</p>
            <button className="ghost" onClick={() => setProblem("")}>
              Dismiss
            </button>
          </div>
        )}
        <div className="page" key={tab}>
          {tab === "Home" && (
            <Home
              inbox={inbox}
              checks={checks}
              pairing={pairing}
              open={() => alerts("Important")}
              category={(name) => alerts("All", name)}
              settings={() => settings("Sync")}
            />
          )}
          {tab === "Alerts" && (
            <Alerts
              items={items}
              loading={!inbox && !inboxError}
              view={view}
              setView={setView}
              query={query}
              clear={() => setQuery("")}
              archive={{ ids: archived, toggle: toggleArchive }}
            />
          )}
          {tab === "Mail" && (
            <Mail
              items={items}
              connected={!!account?.mail}
              counts={mail}
              messages={messages}
              failed={mailError}
              settings={() => settings("Accounts")}
              retry={() => setMailRound((n) => n + 1)}
            />
          )}
          {tab === "Analytics" && (
            <Analytics inbox={inbox} metrics={metrics} failed={metricError} pairing={pairing} settings={() => settings("Sync")} />
          )}
          {tab === "Settings" && (
            <Settings
              section={section}
              setSection={setSection}
              account={account}
              pairing={pairing}
              inbox={inbox}
              motion={motion}
              setMotion={(on) => {
                setMotion(on);
                keep("nexus.motion", on);
              }}
              replay={replay}
              replaying={replaying}
              result={result}
            />
          )}
        </div>
      </main>
    </div>
  );
}
