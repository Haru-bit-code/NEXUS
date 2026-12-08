export type MailItem = {
  id: string;
  sender: string;
  subject: string;
  at: string;
  unread: boolean;
  folder: "Primary" | "Updates" | "Promotions";
  category: string;
  score: number;
  lane: "priority" | "grouped" | "quiet";
};
