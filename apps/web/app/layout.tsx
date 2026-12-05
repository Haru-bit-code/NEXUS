import type { Metadata } from "next";
import "./style.css";
export const metadata: Metadata = {
  title: "NEXUS · Signal workspace",
  description: "A local-first communication inbox.",
};
export default function Layout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
