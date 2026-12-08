// Test preload only: answers Gmail API calls with invented mail so no Google account is needed.
const real = globalThis.fetch;
const mail = [
  ["m1", "Asha Rao <asha@example.test>", "Interview invitation for Tuesday", ["INBOX", "UNREAD"]],
  ["m2", "Shop <deals@example.test>", "Limited time offer on your next transaction", ["INBOX", "CATEGORY_PROMOTIONS"]],
  ["m3", "Bank <alerts@example.test>", "Your OTP is 482913", ["INBOX", "CATEGORY_UPDATES"]],
  ["m4", "Ledger <billing@example.test>", "Invoice 123456789 is ready", ["INBOX", "CATEGORY_UPDATES"]],
];
const json = (value) => Promise.resolve(Response.json(value));
globalThis.fetch = (input, init) => {
  const url = new URL(String(input.url ?? input));
  if (url.host !== "gmail.googleapis.com") return real(input, init);
  if (url.pathname.endsWith("/labels/INBOX")) return json({ messagesTotal: 120, messagesUnread: 7 });
  const id = url.pathname.split("/messages/")[1];
  if (!id) return json({ messages: mail.map((m) => ({ id: m[0] })) });
  const [, from, subject, labelIds] = mail.find((m) => m[0] === id);
  return json({ id, labelIds, internalDate: String(Date.now()), payload: { headers: [{ name: "From", value: from }, { name: "Subject", value: subject }] } });
};
