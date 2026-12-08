// The laptop's copy of the shared classifier. tests/classify.test.mjs holds it to the Python one.
export type Rule = { category: string; score: number; terms: string[] };
export type Model = {
  version: number;
  priors: Record<string, number>;
  weights: Record<string, Record<string, number>>;
  minimumTerms: number;
  confidence: number;
};
export type Signals = { keep: string[]; urgent: string[]; promotion: string[] };

const letterOrDigit = /[\p{L}\p{N}]/u;
const phrase = (w: string) =>
  new RegExp(
    (letterOrDigit.test(w[0]) ? "(?<![a-z0-9])" : "") +
      w.replace(/[.*+?^${}()|[\]\\]/g, "\\$&") +
      (letterOrDigit.test(w[w.length - 1]) ? "(?![a-z0-9])" : ""),
    "i",
  );

export function classifier(rules: Rule[], model: Model, signals: Signals) {
  const keep = signals.keep.map(phrase),
    urgent = signals.urgent.map(phrase),
    promotion = signals.promotion.map(phrase);
  function predict(text: string) {
    const terms = [...new Set(text.match(/[a-z]+/g) ?? [])]
      .filter((t) => Object.hasOwn(model.weights, t))
      .sort();
    if (terms.length < model.minimumTerms) return "other";
    const scores = { ...model.priors };
    for (const t of terms)
      for (const [label, weight] of Object.entries(model.weights[t]))
        scores[label] += weight;
    const best = Object.keys(scores).reduce((a, b) => (scores[b] > scores[a] ? b : a));
    const probability =
      1 / Object.values(scores).reduce((n, v) => n + Math.exp(v - scores[best]), 0);
    return probability >= model.confidence ? best : "other";
  }
  return function decide(text: string) {
    const lowered = text.toLowerCase();
    const rule = rules.find((r) => r.terms.some((t) => lowered.includes(t)));
    const category = rule ? rule.category : predict(lowered);
    let score = rule ? rule.score : category === "other" ? 30 : 55;
    const found = (list: RegExp[]) => list.some((p) => p.test(text));
    if (!found(keep) && found(promotion)) score = Math.min(score, 40);
    else if (found(urgent)) score = Math.max(score, 90);
    const lane = score >= 80 ? "priority" : score >= 50 ? "grouped" : "quiet";
    return { category, score, lane } as const;
  };
}

const oneTime =
  /\b(otp|one[ -]?time|passcode|verification code|authentication code|security code)\b|(?<!\d)\d{3}[ -]\d{3}(?!\d)|(कोड|ओटीपी|पिन)\D{0,20}\d{3,}/i;
const credential = /\b(code|pin|password|verify|verification|log[ -]?in|sign[ -]?in|2fa|cvv)\b/i;
/** Same exclusions as the phone: one-time code wording, or credential wording beside digits. */
export const sensitive = (text: string) =>
  oneTime.test(text) || (credential.test(text) && /\d{3,}/.test(text));
export const mask = (text: string) => text.replace(/\d(?:[ -]?\d){3,}/g, "••••");
