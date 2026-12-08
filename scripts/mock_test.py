#!/usr/bin/env python3
"""Floods NEXUS with the invented mail and notifications and scores what it did.

Wipes NEXUS data on the target, so it runs on an emulator only.
  ./gradlew :app:assembleDebug :mocks:assembleDebug      (in android/)
  python3 scripts/mock_test.py bulk emulator-5586
  python3 scripts/mock_test.py habits emulator-5586
"""
import json, re, sqlite3, subprocess as sp, sys, tempfile, time, xml.etree.ElementTree as ET
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ANDROID = ROOT / "android"
HUB = "dev.nexus.hub"
APPS = ["gmail", "whatsapp", "slack", "linkedin", "bank", "amazon", "instagram", "news"]
MODE, SERIAL = sys.argv[1], sys.argv[2]
if not SERIAL.startswith("emulator-"):
    raise SystemExit("This test clears NEXUS data. Run it against an emulator.")
ITEMS = {a: json.loads((ANDROID / f"mocks/src/{a}/assets/items.json").read_text()) for a in APPS}

def adb(*args, **kw):
    return sp.run(["adb", "-s", SERIAL, *args], check=True, capture_output=True, text=True, timeout=180, **kw).stdout
def sh(command): return adb("shell", command)
def send(app, *extras): sh(f"am broadcast --include-stopped-packages -n dev.nexus.mock.{app}/dev.nexus.mock.Post " + " ".join(extras))
def query(sql):
    with tempfile.TemporaryDirectory() as folder:
        for suffix in ("", "-wal", "-journal"):
            r = sp.run(["adb", "-s", SERIAL, "exec-out", "run-as", HUB, "cat", "databases/nexus.db" + suffix], capture_output=True)
            if r.returncode == 0 and suffix != "-journal" and not r.stdout.startswith(b"cat:"):
                (Path(folder) / ("n.db" + suffix)).write_bytes(r.stdout)
        db = sqlite3.connect(Path(folder) / "n.db")
        try: return db.execute(sql).fetchall()
        finally: db.close()
def inbox(): return query("select title,source,category,score,body,rowid from inbox where mode='device'")
def prefs():
    return {e.get("name"): e.get("value", e.text) for e in ET.fromstring(sh(f"run-as {HUB} cat shared_prefs/controls.xml"))}
def start():
    sh(f"am start -W -n {HUB}/.MainActivity"); time.sleep(4)
def crashes():
    log = adb("logcat", "-d")
    return len(re.findall(rf"ANR in {HUB}|Process: {HUB}", log))

def setup():
    adb("install", "-r", str(ANDROID / "app/build/outputs/apk/debug/app-debug.apk"))
    for app in APPS:
        adb("install", "-r", "-g", str(ANDROID / f"mocks/build/outputs/apk/{app}/debug/mocks-{app}-debug.apk"))
        send(app, "--ez clear true")
    sh(f"pm clear {HUB}"); start(); sh(f"am force-stop {HUB}")
    xml = ('<?xml version="1.0" encoding="utf-8"?><map><boolean name="capture" value="true"/><boolean name="content" value="true"/>'
           '<boolean name="learn" value="true"/><string name="mode">device</string><int name="interval" value="30"/></map>')
    adb("shell", f"run-as {HUB} sh -c 'cat > shared_prefs/controls.xml'", input=xml)
    sh(f"cmd notification allow_listener {HUB}/.NexusListener"); start(); time.sleep(3)
    adb("logcat", "-c")

def bulk():
    setup()
    began = time.time()
    for app in APPS:
        for first in range(0, len(ITEMS[app]), 20):
            send(app, f"--ei from {first}", "--ei count 20"); time.sleep(2.5); send(app, "--ez clear true"); time.sleep(.5)
        print(f"  sent {len(ITEMS[app])} from {app}", flush=True)
    time.sleep(8)
    rows = inbox()
    found = {}
    for title, source, category, score, body, _ in rows:
        for tag in re.findall(r"qz[a-z]{3}", f"{title} {body}"): found[tag] = (category, score)
    report = {"sent": 0, "stored": len(found), "seconds": round(time.time() - began)}
    table, misses = {}, defaultdict(Counter)
    for app, items in ITEMS.items():
        c = Counter()
        for item in items:
            truth, hit = item["truth"], found.get(item["id"])
            c[truth] += 1; report["sent"] += 1
            text = re.sub(r" qz[a-z]{3}$", "", item["text"])
            shape = f"{app}: {item['title'] if item['style'] == 'plain' else item['sender']} | " + re.sub(r"\d+", "N", text)
            if truth == "code":
                if hit: c["code_stored"] += 1; misses["code stored"][shape] += 1
            elif not hit: c["lost"] += 1; misses["not stored (" + truth + ")"][shape] += 1
            elif truth == "important":
                if hit[1] >= 80: c["important_priority"] += 1
                else: misses["important missed"][f"{shape} -> {hit[0]} {hit[1]}"] += 1
            elif hit[1] >= 80: c[truth + "_priority"] += 1; misses[truth + " raised to priority"][f"{shape} -> {hit[0]} {hit[1]}"] += 1
        table[app] = c
    keys = ["important", "important_priority", "normal", "normal_priority", "spam", "spam_priority", "code", "code_stored", "lost"]
    total = sum(table.values(), Counter())
    print("\n" + "app".ljust(10) + "".join(k[:18].rjust(20) for k in keys))
    for app, c in [*table.items(), ("TOTAL", total)]: print(app.ljust(10) + "".join(str(c[k]).rjust(20) for k in keys))
    print("\n", report, "| skipped counter", prefs().get("skippedCodes"))
    stored_text = " ".join(f"{r[0]} {r[4]}" for r in rows) + str(query("select * from memory"))
    secrets = [i["secret"] for items in ITEMS.values() for i in items if i["secret"]]
    print("secret code values found in stored data:", sum(s in stored_text for s in secrets), "of", len(secrets))
    for kind, c in misses.items():
        print(f"\n{kind}: {sum(c.values())}")
        grouped = Counter()
        for shape, n in c.items(): grouped[re.sub(r"(Asha|Ravi|Meera|Imran|Divya|Karthik|Sana|Joseph|Pune|Kochi|Delhi|Chennai|Mumbai)", "X", shape)] += n
        for shape, n in grouped.most_common(12): print(f"  {n:3} x {shape}")
    mail()
    sh(f"am force-stop {HUB}")
    print("\ncold start with a full inbox:", re.search(r"TotalTime: \d+", sh(f"am start -W -n {HUB}/.MainActivity")).group(0), "ms")
    time.sleep(10)
    log = adb("logcat", "-d", "-s", "Choreographer")
    print("longest frame skip logged:", max([int(n) for n in re.findall(r"Skipped (\d+) frames", log)] or [0]), "| NEXUS crashes or ANRs:", crashes())

def mail():
    box = json.loads((ANDROID / "mocks/src/gmail/assets/mailbox.json").read_text())
    now = int(time.time() * 1000)
    api = [{"labelIds": m["labels"], "internalDate": str(now - m["ageDays"] * 86400000),
            "payload": {"headers": [{"name": "From", "value": f"{m['sender']} <{m['address']}>"}, {"name": "Subject", "value": m["subject"]}]}} for m in box]
    adb("shell", f"run-as {HUB} sh -c 'mkdir -p files; cat > files/mockmail.json'", input=json.dumps(api))
    adb("logcat", "-c")
    sh(f"am broadcast -n {HUB}/.MockMailImport"); time.sleep(5)
    print("\nmail scan:", adb("logcat", "-d", "-s", "NexusMock").strip().splitlines()[-1].split("NexusMock: ")[-1])
    truth = defaultdict(Counter)
    for m in box: truth[m["sender"].lower()][m["truth"]] += 1
    people = []
    for who, seen, opened, ignored, score in query("select who,seen,opened,dismissed,score*1.0/seen from memory where source='Mail scan'"):
        score = round(score)
        # Mirrors Memory.level and Person.rank.
        n = opened + ignored
        level = "High" if n >= 3 and opened * 4 >= n * 3 else "Low" if n >= 5 and opened * 4 <= n else "Normal"
        rank = min(score, 40) if level == "Low" else max(score, 85) if level == "High" else score
        people.append((rank, opened - ignored, who, level, seen, opened, ignored, truth[who].most_common(1)[0][0]))
    print("rank  level   seen open ignored  mostly     sender")
    for rank, _, who, level, seen, opened, ignored, kind in sorted(people, reverse=True):
        print(f"{rank:4}  {level:6} {seen:5} {opened:4} {ignored:7}  {kind:9}  {who}")

def habits():
    adb("logcat", "-c")
    def memory(who): return query(f"select seen,opened,dismissed from memory where who='{who}' and source like 'Mock%'")
    def nodes():
        sh("uiautomator dump /data/local/tmp/m.xml"); return list(ET.fromstring(sh("cat /data/local/tmp/m.xml")).iter("node"))
    def pick(app, **want): return next(i for i, x in enumerate(ITEMS[app]) if all(re.search(v, x[k]) for k, v in want.items()))
    def post(app, index, tag):
        send(app, f"--ei from {index}", "--ei count 1", f"--es suffix {tag}"); time.sleep(1.5)
    def react(app, index, tag, how):
        for other in APPS: send(other, "--ez clear true")
        post(app, index, tag); time.sleep(5)  # let any heads-up banner leave
        sh("cmd statusbar expand-notifications"); time.sleep(1.5)
        hit = [n for n in nodes() if tag in (n.get("text") or "")]
        if not hit: sh("cmd statusbar collapse"); return False
        l, t, r, b = map(int, re.findall(r"\d+", hit[0].get("bounds"))); y = (t + b) // 2
        sh(f"input tap {(l + r) // 2} {y}" if how == "open" else f"input swipe 150 {y} 1060 {y} 200")
        time.sleep(2.5); sh("cmd statusbar collapse"); sh("input keyevent HOME"); time.sleep(1); return True
    def result(app, index, tag):
        post(app, index, tag); time.sleep(3)
        r = query(f"select category,score from inbox where body like '%{tag}%' order by rowid desc limit 1"); return r[0] if r else None
    run = "".join(chr(97 + int(d)) for d in str(int(time.time()))[-4:])
    def train(label, app, index, who, how, goal):
        column = 1 if how == "open" else 2
        before = memory(who)[0][column] if memory(who) else 0
        attempts = 0
        while attempts < goal * 3:
            attempts += 1
            react(app, index, f"hb{label}{run}{chr(96 + attempts)}", how)
            if memory(who) and memory(who)[0][column] - before >= goal: break
        print(f"{how}: {who}: {memory(who)[0][column] - before} recorded in {attempts} attempts; memory (seen, opened, ignored) {memory(who)[0]}", flush=True)
    # A group name that appears in no mail, so only these reactions count.
    friend = pick("whatsapp", sender="^College Friends$")
    print("friend before:", result("whatsapp", friend, f"base{run}a"))
    train("o", "whatsapp", friend, "college friends", "open", 4)
    print("friend after opening:", result("whatsapp", friend, f"post{run}a"))
    ad = pick("linkedin", title="jobs for you")
    train("s", "linkedin", ad, "mock linkedin", "swipe", 5)
    print("LinkedIn advert after swiping:", result("linkedin", ad, f"post{run}b"))
    print("LinkedIn interview after swiping:", result("linkedin", pick("linkedin", title="^Interview invitation$"), f"post{run}c"))
    print("keyword mail from a sender the mail scan marked Low:", result("gmail", pick("gmail", sender="^Course Hub$"), f"post{run}d"))
    start(); time.sleep(2)
    for _ in range(8):
        if any(n.get("text") == "Your priority list" for n in nodes()): break
        sh("input swipe 540 1700 540 700 400"); time.sleep(.8)
    sh("input swipe 540 1700 540 900 400"); time.sleep(.8)
    shown = [n.get("text") for n in nodes() if n.get("package") == HUB and n.get("text")]
    print("Home list:", shown[shown.index("Your priority list") + 1:][:12] if "Your priority list" in shown else shown[:12])
    print("removal reasons Android reported:", dict(Counter(re.findall(r"NexusRemoval: reason (\d+)", adb("logcat", "-d", "-s", "NexusRemoval")))))
    print("NEXUS crashes or ANRs:", crashes())

{"bulk": bulk, "habits": habits, "mail": mail}[MODE]()
