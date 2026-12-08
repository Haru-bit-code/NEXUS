#!/usr/bin/env python3
"""Writes invented mail and notifications for the mock apps. Same seed, same files.

Every item carries a truth label: important (should reach priority), normal,
spam (should stay below priority) or code (must never be stored). The labels are
a judgement about what a typical person wants, not output of the app's rules.
"""
import json, random, string
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent / "android" / "mocks" / "src"
NAMES = ["Asha", "Ravi", "Meera", "Imran", "Divya", "Karthik", "Sana", "Joseph"]
CITIES = ["Pune", "Kochi", "Delhi", "Chennai", "Mumbai"]

# app: (count, [(truth, weight, sender, title, text)]). {n} name, {c} city, {a} amount, {k} small number, {code} secret.
CHAT = [
    ("important", 3, "Mum", "Mum", "Call me now, it is urgent"),
    ("important", 2, "Mum", "Mum", "I am at the hospital with dad, please come"),
    ("important", 2, "{n}", "{n}", "Can you pick me up? My train arrives in {k} minutes"),
    ("normal", 8, "{n}", "{n}", "Are we still on for dinner tonight?"),
    ("normal", 6, "{n}", "{n}", "Haha that video was great"),
    ("normal", 5, "College Friends", "College Friends", "{n} shared {k} photos from {c}"),
    ("normal", 3, "{n}", "{n}", "Sent you the payment of {a} for the tickets"),
    ("spam", 4, "Lucky Draw", "Lucky Draw", "Congratulations! You won a prize of {a}. Tap the link"),
    ("spam", 3, "Forwarded", "Forwarded", "Forward this to {k} groups for free data"),
    ("spam", 2, "Easy Loans", "Easy Loans", "Instant loan, no transaction fee, apply today"),
    ("code", 2, "WhatsBiz", "WhatsBiz", "Your verification code is {code}"),
    ("code", 1, "{n}", "{n}", "the otp is {code} dont share"),
]
WORK = [
    ("important", 4, "Priya Menon", "Priya Menon", "Deadline moved to today, need your numbers"),
    ("important", 3, "Incident Bot", "Incident Bot", "Incident opened: checkout is failing for users"),
    ("important", 3, "Priya Menon", "Priya Menon", "Review requested on the release branch"),
    ("normal", 7, "{n}", "{n}", "Notes from standup are in the channel"),
    ("normal", 5, "{n}", "{n}", "Project handoff doc updated"),
    ("normal", 5, "random", "random", "{n}: anyone up for lunch?"),
    ("spam", 3, "Poll Bot", "Poll Bot", "Vote for the office playlist"),
    ("spam", 2, "Integrations", "Integrations", "Try our premium add-on free for {k} days"),
    ("code", 1, "Security", "Security", "Sign in code {code}"),
]
JOBS = [
    ("important", 4, "", "Interview invitation", "Interview scheduled with a company in {c}"),
    ("important", 3, "", "Recruiter message", "A recruiter replied to your application"),
    ("important", 2, "", "Job offer", "Your job offer letter is ready to sign"),
    ("normal", 6, "", "Application viewed", "Your application was viewed in {c}"),
    ("normal", 5, "", "New connection", "{n} accepted your invitation"),
    ("spam", 6, "", "{k} jobs for you", "New roles in {c} you may like"),
    ("spam", 4, "", "Ace every interview", "Buy our interview course at half price"),
    ("spam", 3, "", "Who viewed you", "Upgrade to Premium to see {k} viewers"),
]
BANK = [
    ("important", 5, "", "Debit alert", "Rs {a} debited from your account at {c}"),
    ("important", 3, "", "Security alert", "Unrecognized sign-in to your account from {c}"),
    ("important", 3, "", "Payment due", "Card payment due in {k} days"),
    ("important", 3, "", "Salary", "Your salary has been credited"),
    ("normal", 4, "", "Statement ready", "Your monthly statement is ready"),
    ("spam", 4, "", "Pre-approved loan", "Get a loan of Rs {a} instantly"),
    ("spam", 3, "", "Reward points", "Earn double points on every transaction this week"),
    ("code", 8, "", "Bank", "{code} is your OTP for a payment of Rs {a}"),
    ("code", 3, "", "Bank", "Your PIN is {code}"),
    ("code", 2, "", "बैंक", "आपका कोड {code} है"),
]
SHOP = [
    ("important", 4, "", "Out for delivery", "Your parcel arrives today, keep cash of Rs {a} ready"),
    ("important", 2, "", "Payment failed", "Payment failed for your order, retry to keep it"),
    ("normal", 6, "", "Order shipped", "Your order has shipped from {c}"),
    ("normal", 4, "", "Delivered", "Your parcel was delivered"),
    ("spam", 7, "", "Mega sale", "Up to {k}0% off ends tonight"),
    ("spam", 4, "", "Cart reminder", "Items in your cart are waiting"),
    ("spam", 3, "", "Cashback", "You will be paid you cashback on a payment of Rs {a}"),
    ("code", 3, "", "Delivery", "Share OTP {code} with the delivery agent"),
]
SOCIAL = [
    ("normal", 6, "", "New follower", "{n} started following you"),
    ("normal", 6, "", "Like", "{n} and {k} others liked your post"),
    ("normal", 3, "", "Comment", "{n} commented on your photo"),
    ("spam", 5, "", "Suggested", "Reels you might enjoy"),
    ("spam", 3, "", "Sponsored", "This invoice template went viral, see why"),
    ("important", 2, "", "Security alert", "Suspicious login attempt from {c}"),
    ("code", 2, "", "Login", "Use {code} to log in"),
]
NEWS = [
    ("normal", 5, "", "Morning brief", "Top stories from {c}"),
    ("normal", 3, "", "AI research", "A new model release changes inference costs"),
    ("spam", 5, "", "Breaking", "You will not believe what this actor did"),
    ("spam", 3, "", "Fraud files", "Watch our new crime drama about a fraud"),
    ("important", 1, "", "Severe weather", "Red alert: flooding expected in {c} tonight"),
]
# Mail: (truth, weight, sender, address, subject, labels)
MAIL = [
    ("important", 4, "Priya Menon", "priya@work.example", "Deadline today for the quarterly report", ["INBOX"]),
    ("important", 3, "Priya Menon", "priya@work.example", "Review requested: budget draft", ["INBOX", "STARRED"]),
    ("important", 4, "Talent Team", "talent@hire.example", "Interview invitation for next week", ["INBOX"]),
    ("important", 3, "City Bank", "alerts@bank.example", "Invoice and payment due reminder", ["INBOX"]),
    ("important", 2, "Account Security", "security@mail.example", "Security alert on your account", ["INBOX"]),
    ("important", 2, "Dad", "dad@family.example", "Tickets for the wedding", ["INBOX", "STARRED"]),
    ("normal", 7, "{n}", "{n}@friends.example", "Photos from {c}", ["INBOX"]),
    ("normal", 6, "Team Calendar", "calendar@work.example", "Standup notes and project handoff", ["INBOX"]),
    ("normal", 4, "Library", "desk@library.example", "Your book is due soon", ["INBOX"]),
    ("normal", 3, "City Power", "bill@power.example", "Your electricity statement", ["INBOX"]),
    ("spam", 9, "Mega Mart", "deals@megamart.example", "Flat {k}0% off this weekend", ["INBOX", "CATEGORY_PROMOTIONS"]),
    ("spam", 6, "Course Hub", "news@coursehub.example", "Crack any interview in {k} days", ["INBOX", "CATEGORY_PROMOTIONS"]),
    ("spam", 5, "Prize Desk", "win@prize.example", "You won a transaction bonus", ["INBOX"]),
    ("spam", 4, "Travel Deals", "go@travel.example", "Invoice-free holidays to {c}", ["INBOX", "CATEGORY_PROMOTIONS"]),
    ("code", 4, "Login Service", "no-reply@login.example", "Your verification code is {code}", ["INBOX"]),
]
APPS = {  # flavor: (templates, notification count, style)
    "gmail": (MAIL, 150, "email"), "whatsapp": (CHAT, 100, "message"), "slack": (WORK, 70, "message"),
    "linkedin": (JOBS, 60, "plain"), "bank": (BANK, 60, "plain"), "amazon": (SHOP, 60, "plain"),
    "instagram": (SOCIAL, 60, "plain"), "news": (NEWS, 40, "plain"),
}

def marker(i):
    """Letters only, so the tag neither looks like a code nor matches a rule."""
    return "qz" + "".join(string.ascii_lowercase[(i // 26 ** p) % 26] for p in (2, 1, 0))

def fill(text, values):
    return text.format(**values)

def build():
    rng = random.Random(20261205)
    serial = 0
    def values():
        return {"n": rng.choice(NAMES), "c": rng.choice(CITIES), "a": rng.choice([99, 450, 1200, 7500, 32000]),
                "k": rng.randint(2, 9), "code": str(rng.randint(100000, 999999))}
    out = {}
    for app, (templates, count, style) in APPS.items():
        items = []
        for template in rng.choices(templates, weights=[t[1] for t in templates], k=count):
            v = values()
            if style == "email":
                truth, _, sender, _, subject, _ = template
                sender, title, text = fill(sender, v), fill(sender, v), fill(subject, v)
            else:
                truth, _, sender, title, text = template
                sender, title, text = fill(sender, v), fill(title, v), fill(text, v)
            tag = marker(serial); serial += 1
            items.append({"id": tag, "truth": truth, "style": style, "sender": sender, "title": title,
                          "text": f"{text} {tag}", "secret": v["code"] if truth == "code" else ""})
        out[app] = items
    mails = []
    for template in rng.choices(MAIL, weights=[t[1] for t in MAIL], k=400):
        truth, _, sender, address, subject, labels = template
        v = values(); labels = list(labels)
        # A simulated owner: reads important mail, some normal mail and little spam.
        if rng.random() > {"important": .92, "normal": .6, "spam": .08, "code": .7}[truth]:
            labels.append("UNREAD")
        mails.append({"truth": truth, "sender": fill(sender, v), "address": fill(address, v).lower(),
                      "subject": fill(subject, v), "labels": labels, "ageDays": rng.randint(0, 89)})
    return out, mails

def main():
    apps, mails = build()
    for app, items in apps.items():
        folder = ROOT / app / "assets"; folder.mkdir(parents=True, exist_ok=True)
        (folder / "items.json").write_text(json.dumps(items, ensure_ascii=False, indent=0) + "\n")
    (ROOT / "gmail" / "assets" / "mailbox.json").write_text(json.dumps(mails, ensure_ascii=False, indent=0) + "\n")
    print({a: len(i) for a, i in apps.items()}, "mailbox", len(mails))

if __name__ == "__main__":
    main()
