// The laptop (TypeScript) and backend (Python) classifiers must agree on the same text.
import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { existsSync, readFileSync, readdirSync } from "node:fs";
import test from "node:test";
import { classifier, mask, sensitive } from "../packages/contracts/classify.ts";

const read = (path) => JSON.parse(readFileSync(new URL("../" + path, import.meta.url)));
const assets = "packages/contracts/assets/";
const texts = [
  ...read("android/app/src/test/resources/holdout.json").map((x) => x.text),
  ...read(assets + "demo.json").map((x) => x.title + " " + x.preview),
  ...readdirSync(new URL("../android/mocks/src", import.meta.url)).flatMap((app) => {
    const path = `android/mocks/src/${app}/assets/items.json`;
    if (!existsSync(new URL("../" + path, import.meta.url))) return [];
    return read(path).map((x) => [x.title, x.text ?? x.body ?? ""].join(" "));
  }),
];

test("same category, score and lane as Python", () => {
  const python = JSON.parse(
    execFileSync(
      ".venv/bin/python",
      [
        "-c",
        `import json,sys,pathlib
from backend.nexus.intelligence.classifier import Classifier
a=pathlib.Path("${assets}")
c=Classifier(*[json.loads((a/n).read_text()) for n in ("rules.json","classifier-v1.json","signals.json")])
print(json.dumps([[d.category,d.score,d.lane] for d in map(c.decide,json.load(sys.stdin))]))`,
      ],
      { input: JSON.stringify(texts), cwd: new URL("..", import.meta.url), maxBuffer: 1e7 },
    ),
  );
  const decide = classifier(...["rules.json", "classifier-v1.json", "signals.json"].map((n) => read(assets + n)));
  assert.ok(texts.length > 300, `only ${texts.length} phrases`);
  texts.forEach((text, i) => {
    const d = decide(text);
    assert.deepEqual([d.category, d.score, d.lane], python[i], text);
  });
});

test("sign-in codes are recognised and long numbers masked", () => {
  for (const text of ["Your OTP is 4821", "Use 482 913 to continue", "Login code 99120", "आपका ओटीपी 4821"])
    assert.ok(sensitive(text), text);
  assert.ok(!sensitive("Payment of 7500 received"));
  assert.equal(mask("Account 123456789 updated"), "Account •••• updated");
});
