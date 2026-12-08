import type { Snapshot } from "../../../../packages/contracts/model";
import { Activity, Donut } from "../charts";
import { Icon } from "../Icon";
import { activity, channelName, important, tally, threads } from "../insights";
import type { Pairing } from "../usePairing";
import { Card, Score, Stat } from "../ui";

export type Check = { name: string; ok: boolean; detail: string };

export default function Home({
  inbox,
  checks,
  pairing,
  open,
  category,
  settings,
}: {
  inbox: Snapshot | null;
  checks: Check[];
  pairing: Pairing;
  open: () => void;
  category: (name: string) => void;
  settings: () => void;
}) {
  if (!inbox) return <div className="skeleton" role="status">Loading the local inbox…</div>;
  const items = inbox.items;
  const high = items.filter(important).length;
  const filtered = items.length - high;
  const runs = inbox.runs ?? [];
  const done = runs.filter((r) => r.status === "delivered").length;
  const top = threads(items)
    .sort((a, b) => b.top.score - a.top.score)
    .slice(0, 4);
  const ok = checks.filter((c) => c.ok).length;
  return (
    <div className="home">
      <div className="stats">
        <Stat icon="Alerts" label="Notifications" value={items.length} detail="in the sample inbox" />
        <Stat icon="security" label="Important" value={high} detail="score 80 or higher" />
        <Stat
          icon="filter"
          label="Filtered"
          value={filtered}
          detail={`${items.length ? Math.round((filtered / items.length) * 100) : 0}% kept out of priority`}
        />
        <Stat
          icon="clock"
          label="Router runs"
          value={runs.length}
          detail={runs.length ? `${Math.round((done / runs.length) * 100)}% delivered` : "none yet"}
        />
      </div>
      <Card title="Notification activity" className="span-6">
        <Activity data={activity(items)} />
      </Card>
      <Card title="By channel" className="span-3">
        <Donut unit="signals" data={tally(items, (x) => channelName[x.channel] ?? x.channel)} />
      </Card>
      <Card title="Android app" className="span-3 device">
        <span className={pairing.counts ? "pill good" : "pill"}>{pairing.state}</span>
        <dl>
          <div>
            <dt>Classifier</dt>
            <dd>Rules + offline model</dd>
          </div>
          <div>
            <dt>Importance threshold</dt>
            <dd>80 / 100</dd>
          </div>
          <div>
            <dt>Phone alerts shared</dt>
            <dd>
              {pairing.counts
                ? Object.values(pairing.counts).reduce((a, b) => a + b, 0)
                : "—"}
            </dd>
          </div>
        </dl>
        <div className="meter" role="img" aria-label="Alerts scoring 80 or higher are important">
          <i style={{ left: "80%" }} />
        </div>
        <button className="ghost" onClick={settings}>
          {pairing.pair ? "Manage pairing" : "Pair your phone"}
        </button>
      </Card>
      <Card
        title="Top priority alerts"
        className="span-6"
        action={
          <button className="link" onClick={open}>
            View all
          </button>
        }
      >
        <ul className="rows">
          {top.map(({ id, top: x }) => (
            <li key={id}>
              <span className="tile">
                <Icon name={x.channel === "sms" ? "sms" : x.category} />
              </span>
              <span className="signal-text">
                <strong>{x.title}</strong>
                <small>{x.sender}</small>
              </span>
              <Score value={x.score} lane={x.lane} />
            </li>
          ))}
        </ul>
      </Card>
      <Card title="Summary" className="span-3">
        <p className="muted">
          {high} of {items.length} sample signals need attention.
        </p>
        <div className="chips">
          {tally(items, (x) => x.category).map(([name, n]) => (
            <button key={name} className="chip" onClick={() => category(name)}>
              {name} <b>{n}</b>
            </button>
          ))}
        </div>
        <button onClick={open}>Review priority</button>
      </Card>
      <Card title="System health" className="span-3">
        <p className="health">
          <b>
            {ok}/{checks.length}
          </b>{" "}
          checks passing
        </p>
        <ul className="checks">
          {checks.map((c) => (
            <li key={c.name} className={c.ok ? "good" : "warn"}>
              <i aria-hidden>{c.ok ? "✓" : "!"}</i>
              <span>{c.name}</span>
              <small>{c.detail}</small>
            </li>
          ))}
        </ul>
      </Card>
    </div>
  );
}
