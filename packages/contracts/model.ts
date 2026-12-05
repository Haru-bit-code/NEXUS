export const categories = [
  "security",
  "jobs",
  "finance",
  "work",
  "ai-tech",
  "other",
] as const;
export const lanes = ["priority", "grouped", "quiet"] as const;
export type Category = (typeof categories)[number];
export type Lane = (typeof lanes)[number];
export type Decision = { category: Category; score: number; lane: Lane };
export type Routed = {
  version: 1;
  eventId: string;
  category: Category;
  lane: Lane;
};
export type DemoItem = Decision & {
  id: string;
  sender: string;
  source: string;
  title: string;
  preview: string;
  channel: string;
  thread: string;
  critical: boolean;
  at: string;
};
export type WorkerRun = {
  at: string;
  delivered: number;
  status: "delivered" | "retry";
};
export type Snapshot = {
  runs: WorkerRun[];
  mode: "demo";
  items: DemoItem[];
  pending: number;
};
export type Metrics = {
  mode: "demo";
  total: number;
  categories: Partial<Record<Category, number>>;
  lanes: Partial<Record<Lane, number>>;
};
