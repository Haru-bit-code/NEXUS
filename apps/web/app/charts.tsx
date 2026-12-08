"use client";
import { useState } from "react";
import type { Bucket } from "./insights";

/** Validated against the dark card surface: fixed order, never cycled. */
export const slots = ["#199e70", "#3987e5", "#c98500", "#9085e9", "#d55181"];

export function Activity({ data }: { data: Bucket[] }) {
  const [at, setAt] = useState<number | null>(null);
  if (!data.length) return <p className="muted">No activity yet.</p>;
  const W = 600,
    H = 190,
    peak = Math.max(1, ...data.map((d) => d.received));
  const x = (i: number) => ((i + 0.5) * W) / data.length;
  const y = (v: number) => H - 8 - (v / peak) * (H - 24);
  const line = (key: "received" | "important") =>
    data
      .map((d, i) => {
        if (!i) return `M${x(0)},${y(d[key])}`;
        const mid = (x(i - 1) + x(i)) / 2;
        return `C${mid},${y(data[i - 1][key])} ${mid},${y(d[key])} ${x(i)},${y(d[key])}`;
      })
      .join("");
  const series = [
    ["received", "Received", slots[1]],
    ["important", "Important", slots[0]],
  ] as const;
  const hover = at === null ? null : data[at];
  return (
    <figure className="chart">
      <div className="keys">
        {series.map(([key, name, color]) => (
          <span key={key}>
            <i style={{ background: color }} />
            {name}
          </span>
        ))}
        <span className="peak">Peak {peak} per interval</span>
      </div>
      <div className="plot" onPointerLeave={() => setAt(null)}>
        <svg viewBox={`0 0 ${W} ${H}`} preserveAspectRatio="none" aria-hidden>
          {[0, 0.5, 1].map((t) => (
            <line key={t} x1="0" x2={W} y1={y(peak * t)} y2={y(peak * t)} className="grid-line" />
          ))}
          {series.map(([key, , color]) => (
            <g key={key}>
              <path d={`${line(key)}L${x(data.length - 1)},${H}L${x(0)},${H}Z`} fill={color} opacity="0.12" />
              <path d={line(key)} fill="none" stroke={color} strokeWidth="2" vectorEffect="non-scaling-stroke" />
            </g>
          ))}
          {at !== null && <line x1={x(at)} x2={x(at)} y1="0" y2={H} className="cross" />}
        </svg>
        <div className="hits">
          {data.map((d, i) => (
            <button
              key={i}
              type="button"
              aria-label={`${d.label}: ${d.received} received, ${d.important} important`}
              onPointerEnter={() => setAt(i)}
              onFocus={() => setAt(i)}
              onBlur={() => setAt(null)}
            />
          ))}
        </div>
        {hover && (
          <div className="tip" style={{ left: `${((at! + 0.5) / data.length) * 100}%` }}>
            <b>{hover.label} UTC</b>
            <span>{hover.received} received</span>
            <span>{hover.important} important</span>
          </div>
        )}
      </div>
      <div className="axis">
        {data.map((d, i) => (
          <span key={i}>{d.label}</span>
        ))}
      </div>
    </figure>
  );
}

export function Donut({ data, unit }: { data: [string, number][]; unit: string }) {
  const [at, setAt] = useState<number | null>(null);
  const total = data.reduce((n, d) => n + d[1], 0);
  const rows: [string, number][] =
    data.length > 5
      ? [...data.slice(0, 4), ["Others", data.slice(4).reduce((n, d) => n + d[1], 0)]]
      : data;
  let offset = 0;
  return (
    <div className="donut">
      <div className="ring">
        <svg viewBox="0 0 120 120" aria-hidden>
          <circle cx="60" cy="60" r="48" className="track" />
          {rows.map(([name, n], i) => {
            const part = (n / Math.max(1, total)) * 100;
            const start = offset;
            offset += part;
            return (
              <circle
                key={name}
                cx="60"
                cy="60"
                r="48"
                pathLength="100"
                stroke={slots[i]}
                strokeDasharray={`${Math.max(0, part - 0.8)} 100`}
                strokeDashoffset={-start}
                className={at === i ? "arc on" : "arc"}
                onPointerEnter={() => setAt(i)}
                onPointerLeave={() => setAt(null)}
              />
            );
          })}
        </svg>
        <div>
          <b>{at === null ? total : rows[at]?.[1]}</b>
          <small>{at === null ? unit : rows[at]?.[0]}</small>
        </div>
      </div>
      <ul>
        {rows.map(([name, n], i) => (
          <li key={name} onPointerEnter={() => setAt(i)} onPointerLeave={() => setAt(null)}>
            <i style={{ background: slots[i] }} />
            <span>{name}</span>
            <b>{Math.round((n / Math.max(1, total)) * 100)}%</b>
          </li>
        ))}
      </ul>
    </div>
  );
}

/** One measure across named rows, so a single hue with a value on every bar. */
export function Bars({ data }: { data: [string, number][] }) {
  const peak = Math.max(1, ...data.map((d) => d[1]));
  return (
    <ul className="bars">
      {data.map(([name, n]) => (
        <li key={name} title={`${name}: ${n}`}>
          <span>{name}</span>
          <div>
            <i style={{ width: `${(n / peak) * 100}%` }} />
          </div>
          <b>{n}</b>
        </li>
      ))}
    </ul>
  );
}
