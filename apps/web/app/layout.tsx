import type { Metadata, Viewport } from "next";
import "./style.css";
export const metadata: Metadata = {
  title: "NEXUS · AI Communication Hub",
  description: "A local-first communication inbox.",
};
export const viewport: Viewport = { themeColor: "#12231c" };
export default function Layout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
