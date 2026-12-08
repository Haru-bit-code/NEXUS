import rules from "../../../packages/contracts/assets/rules.json";
import model from "../../../packages/contracts/assets/classifier-v1.json";
import signals from "../../../packages/contracts/assets/signals.json";
import { classifier, mask, sensitive, type Model } from "../../../packages/contracts/classify";
import type { MailItem } from "./mail";

const decide = classifier(rules, model as unknown as Model, signals);
const base = "https://gmail.googleapis.com/gmail/v1/users/me/messages";

type Raw = {
  id: string;
  labelIds?: string[];
  internalDate?: string;
  payload?: { headers?: { name: string; value: string }[] };
};
function shape(raw: Raw): MailItem {
  const header = (name: string) =>
    raw.payload?.headers?.find((h) => h.name.toLowerCase() === name)?.value ?? "";
  const from = header("from"),
    subject = header("subject");
  const named = /^\s*"?([^"<]*?)"?\s*<([^>]*)>\s*$/.exec(from);
  const sender = (named ? named[1].trim() || named[2].split("@")[0] : from.split("@")[0]).trim();
  const labels = raw.labelIds ?? [];
  const hidden = sensitive(subject);
  const decision = hidden ? { category: "security", score: 0, lane: "quiet" as const } : decide(subject);
  return {
    id: raw.id,
    sender: mask(sender || "Unknown sender").slice(0, 80),
    subject: hidden ? "Hidden: looks like a sign-in code" : mask(subject || "(no subject)").slice(0, 200),
    at: new Date(Number(raw.internalDate ?? 0)).toISOString(),
    unread: labels.includes("UNREAD"),
    folder: labels.includes("CATEGORY_PROMOTIONS")
      ? "Promotions"
      : labels.some((l) => l === "CATEGORY_UPDATES" || l === "CATEGORY_FORUMS" || l === "CATEGORY_SOCIAL")
        ? "Updates"
        : "Primary",
    category: decision.category,
    score: decision.score,
    lane: decision.lane,
  };
}

/** Sender, subject and labels of recent inbox mail. Bodies are never requested and nothing is stored. */
export async function recentMail(
  token: string,
): Promise<{ ok: true; messages: MailItem[] } | { ok: false; status: number }> {
  const get = (url: string) =>
    fetch(url, {
      headers: { Authorization: "Bearer " + token },
      cache: "no-store",
      signal: AbortSignal.timeout(8000),
    });
  const list = await get(base + "?maxResults=40&labelIds=INBOX&fields=messages/id");
  if (!list.ok) return { ok: false, status: list.status };
  const ids: string[] = ((await list.json()).messages ?? [])
    .map((m: { id: string }) => m.id)
    .filter((id: string) => /^[A-Za-z0-9]+$/.test(id));
  const messages: MailItem[] = [];
  for (let i = 0; i < ids.length; i += 8) {
    const batch = await Promise.all(
      ids.slice(i, i + 8).map(async (id) => {
        const res = await get(
          `${base}/${id}?format=metadata&metadataHeaders=From&metadataHeaders=Subject&fields=id,labelIds,internalDate,payload/headers`,
        );
        return res.ok ? shape(await res.json()) : null;
      }),
    );
    messages.push(...batch.filter((x): x is MailItem => x !== null));
  }
  return { ok: true, messages };
}
