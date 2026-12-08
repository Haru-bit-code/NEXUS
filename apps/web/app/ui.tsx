"use client";
import type { Lane } from "../../../packages/contracts/model";
import { Icon } from "./Icon";
import { clock, threads } from "./insights";
import type { DemoItem } from "../../../packages/contracts/model";

export function Card({
  title,
  action,
  className = "",
  children,
}: {
  title?: string;
  action?: React.ReactNode;
  className?: string;
  children: React.ReactNode;
}) {
  return (
    <section className={"glass card " + className}>
      {title && (
        <div className="card-head">
          <h2>{title}</h2>
          {action}
        </div>
      )}
      {children}
    </section>
  );
}
export function Stat({
  icon,
  label,
  value,
  detail,
}: {
  icon: string;
  label: string;
  value: React.ReactNode;
  detail: string;
}) {
  return (
    <section className="glass card stat">
      <span className="tile">
        <Icon name={icon} />
      </span>
      <div>
        <small>{label}</small>
        <b>{value}</b>
        <em>{detail}</em>
      </div>
    </section>
  );
}
export function Score({ value, lane }: { value: number; lane: Lane }) {
  return (
    <span className={"score " + lane} title={`Score ${value} of 100, ${lane}`}>
      {value}
    </span>
  );
}
export function Feed({
  items,
  empty = "No signals match this view.",
  archive,
}: {
  items: DemoItem[];
  empty?: string;
  archive?: { ids: string[]; toggle: (id: string) => void };
}) {
  const list = threads(items);
  if (!list.length) return <p className="muted">{empty}</p>;
  return (
    <div className="feed">
      {list.map(({ id, rows, top }) => (
        <details className="signal" key={id}>
          <summary>
            <span className="tile">
              <Icon name={top.channel === "sms" ? "sms" : top.category} />
            </span>
            <span className="signal-text">
              <strong>
                {top.title}
                {rows.length > 1 && <small> · {rows.length} messages</small>}
              </strong>
              <small>
                {top.sender} · {top.source}
              </small>
            </span>
            <time>{clock(top.at)}</time>
            <Score value={top.score} lane={top.lane} />
          </summary>
          <div className="messages">
            {rows.map((m) => (
              <div key={m.id}>
                <b>{m.title}</b>
                <p>{m.preview}</p>
                <small>
                  {m.category} · {m.lane} · {clock(m.at)} UTC
                </small>
              </div>
            ))}
            {archive && (
              <button type="button" className="ghost" onClick={() => archive.toggle(id)}>
                <Icon name="archive" size={15} />
                {archive.ids.includes(id) ? "Restore" : "Archive"}
              </button>
            )}
          </div>
        </details>
      ))}
    </div>
  );
}
export function Tabs<T extends string>({
  options,
  value,
  choose,
  label,
}: {
  options: readonly T[];
  value: T;
  choose: (next: T) => void;
  label: string;
}) {
  return (
    <div className="tabs" role="group" aria-label={label}>
      {options.map((o) => (
        <button type="button" key={o} aria-pressed={value === o} onClick={() => choose(o)}>
          {o}
        </button>
      ))}
    </div>
  );
}
