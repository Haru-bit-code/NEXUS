import type { DemoItem } from "../../../../packages/contracts/model";
import { threads } from "../insights";
import { Card, Feed, Tabs } from "../ui";

export const alertViews = ["All", "Important", "Grouped", "Quiet", "SMS", "Archived"] as const;
export type AlertView = (typeof alertViews)[number];

export default function Alerts({
  items,
  loading,
  view,
  setView,
  query,
  clear,
  archive,
}: {
  items: DemoItem[];
  loading: boolean;
  view: AlertView;
  setView: (v: AlertView) => void;
  query: string;
  clear: () => void;
  archive: { ids: string[]; toggle: (id: string) => void };
}) {
  const q = query.trim().toLowerCase();
  const shown = items.filter((x) => {
    if (archive.ids.includes(x.thread) !== (view === "Archived")) return false;
    const inView =
      view === "All" ||
      view === "Archived" ||
      (view === "SMS"
        ? x.channel === "sms"
        : x.lane === (view === "Important" ? "priority" : view.toLowerCase()));
    return inView && [x.title, x.sender, x.category, x.preview].join(" ").toLowerCase().includes(q);
  });
  const high = shown.filter((x) => x.lane === "priority");
  const rest = shown.filter((x) => x.lane !== "priority");
  return (
    <>
      <div className="toolbar">
        <Tabs label="Alert view" options={alertViews} value={view} choose={setView} />
        {q && (
          <button className="chip" onClick={clear}>
            “{query}” ✕
          </button>
        )}
      </div>
      {loading ? (
        <div className="skeleton" role="status">Loading the local inbox…</div>
      ) : !shown.length ? (
        <Card>
          <p className="muted">
            {view === "Archived" && !q
              ? "Nothing archived in this browser."
              : "No signals match this view."}
          </p>
        </Card>
      ) : (
        <>
          {high.length > 0 && (
            <Card title="High priority" action={<span className="pill">{threads(high).length}</span>}>
              <Feed items={high} archive={archive} />
            </Card>
          )}
          {rest.length > 0 && (
            <Card title="Everything else" action={<span className="pill">{threads(rest).length}</span>}>
              <Feed items={rest} archive={archive} />
            </Card>
          )}
        </>
      )}
    </>
  );
}
