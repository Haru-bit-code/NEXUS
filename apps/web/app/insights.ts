import type { DemoItem } from "../../../packages/contracts/model";

export type Thread = { id: string; top: DemoItem; rows: DemoItem[] };
/** One entry per conversation, carrying its strongest signal. Input order is kept. */
export function threads(items: DemoItem[]): Thread[] {
  const map = new Map<string, DemoItem[]>();
  for (const item of items)
    map.set(item.thread, [...(map.get(item.thread) ?? []), item]);
  return [...map.entries()].map(([id, rows]) => ({
    id,
    rows,
    top: rows.reduce((a, b) => (b.score > a.score ? b : a)),
  }));
}
export const important = (x: DemoItem) => x.lane === "priority";
export const clock = (at: string) => at.slice(11, 16);

export type Bucket = { label: string; received: number; important: number };
/** Equal time slices across the span of the inbox. */
export function activity(items: DemoItem[], count = 4): Bucket[] {
  const times = items.map((x) => Date.parse(x.at)).filter(Number.isFinite);
  if (!times.length) return [];
  const start = Math.min(...times),
    step = Math.max(60000, (Math.max(...times) - start) / count);
  const out = Array.from({ length: count }, (_, i) => ({
    label: clock(new Date(start + i * step).toISOString()),
    received: 0,
    important: 0,
  }));
  for (const item of items) {
    const i = Math.min(
      count - 1,
      Math.floor((Date.parse(item.at) - start) / step),
    );
    if (!out[i]) continue;
    out[i].received++;
    if (important(item)) out[i].important++;
  }
  return out;
}
export function tally<T>(items: T[], key: (x: T) => string): [string, number][] {
  const map = new Map<string, number>();
  for (const item of items) map.set(key(item), (map.get(key(item)) ?? 0) + 1);
  return [...map.entries()].sort((a, b) => b[1] - a[1]);
}
export const channelName: Record<string, string> = {
  notification: "App alerts",
  mail: "Mail",
  sms: "SMS",
};
