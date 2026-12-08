import { categories, lanes, type Metrics, type Snapshot } from "../../../../packages/contracts/model";
import { Activity, Bars, Donut } from "../charts";
import { activity, tally } from "../insights";
import type { Pairing } from "../usePairing";
import { Card, Stat } from "../ui";

export default function Analytics({
  inbox,
  metrics,
  failed,
  pairing,
  settings,
}: {
  inbox: Snapshot | null;
  metrics: Metrics | null;
  failed: boolean;
  pairing: Pairing;
  settings: () => void;
}) {
  const items = inbox?.items ?? [];
  const average = items.length
    ? Math.round(items.reduce((n, x) => n + x.score, 0) / items.length)
    : 0;
  return (
    <>
      {failed && (
        <p role="alert" className="glass card note bad">
          Analytics service unavailable. Figures below may be out of date.
        </p>
      )}
      <div className="stats three">
        <Stat icon="Analytics" label="Processed" value={metrics?.total ?? "—"} detail="events counted by analytics" />
        <Stat icon="clock" label="Waiting" value={inbox?.pending ?? "—"} detail="events queued" />
        <Stat icon="security" label="Average score" value={inbox ? average : "—"} detail="across the sample inbox" />
      </div>
      <div className="split">
        <Card title="Notification trend" className="wide">
          <Activity data={activity(items)} />
        </Card>
        <Card title="Routing lanes">
          <Donut unit="processed" data={lanes.map((l) => [l, metrics?.lanes[l] ?? 0])} />
        </Card>
        <Card title="Categories" className="wide">
          <Bars data={categories.map((c) => [c, metrics?.categories[c] ?? 0])} />
        </Card>
        <Card title="Top senders">
          <Bars data={tally(items, (x) => x.sender).slice(0, 5)} />
        </Card>
      </div>
      <Card title="Your phone">
        {pairing.counts ? (
          <Bars data={categories.map((c) => [c, pairing.counts![c]])} />
        ) : (
          <>
            <p className="muted">
              Pair your phone to see its category totals here. No sender or message text is shared.
            </p>
            <button className="ghost" onClick={settings}>
              Open pairing
            </button>
          </>
        )}
      </Card>
      <details className="glass card table">
        <summary>Table view</summary>
        <table>
          <thead>
            <tr>
              <th>Time (UTC)</th>
              <th>Received</th>
              <th>Important</th>
            </tr>
          </thead>
          <tbody>
            {activity(items).map((b) => (
              <tr key={b.label}>
                <td>{b.label}</td>
                <td>{b.received}</td>
                <td>{b.important}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </>
  );
}
