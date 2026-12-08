export const paths: Record<string, string> = {
  Home: "M3 10 12 3l9 7v10H15v-6H9v6H3Z",
  Alerts: "M5 17h14l-2-4V9a5 5 0 0 0-10 0v4ZM10 20h4",
  Mail: "M3 5h18v14H3z M3 6l9 7 9-7",
  Analytics: "M4 20V4 M4 20h17 M8 16v-4 M13 16V7 M18 16v-7",
  Settings: "M4 6h6m4 0h6M4 12h10m4 0h2M4 18h2m4 0h10 M10 3v6m4 0v6m-8 0v6",
  sms: "M3 4h18v13H9l-5 4v-4H3z M7 9h10 M7 12h7",
  security: "M12 2l8 4v6q0 6-8 10-8-4-8-10V6Z M8 12l3 3 5-6",
  jobs: "M3 8h18v12H3z M8 8V5h8v3 M3 12q9 4 18 0",
  finance: "M3 6h18v13H3z M3 10h18 M6 15h4",
  work: "M3 6h7l2 3h9v11H3z",
  "ai-tech":
    "M6 6h12v12H6z M9 2v4m6-4v4M9 18v4m6-4v4M2 9h4m-4 6h4m12-6h4m-4 6h4",
  other: "M5 6h14M5 12h14M5 18h9",
  search: "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14Z M16 16l5 5",
  filter: "M3 5h18l-7 8v6l-4-2v-4Z",
  clock: "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18Z M12 7v5l4 2",
  phone: "M7 2h10v20H7z M11 18h2",
  laptop: "M4 5h16v11H4z M2 19h20",
  archive: "M3 4h18v5H3z M5 9v11h14V9 M9 13h6",
};
export function Icon({ name, size = 20 }: { name: string; size?: number }) {
  return (
    <svg
      viewBox="0 0 24 24"
      width={size}
      height={size}
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d={paths[name] ?? paths.other} />
    </svg>
  );
}
export function Mark() {
  return (
    <svg aria-hidden="true" viewBox="0 0 40 40" width="40" height="40">
      <rect width="40" height="40" fill="#1f4333" rx="12" />
      <path
        d="M9 28C14 6 15 12 20 21S26 33 31 12"
        fill="none"
        stroke="#7ee2ae"
        strokeWidth="4"
        strokeLinecap="round"
      />
    </svg>
  );
}
