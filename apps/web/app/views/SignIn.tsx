import { Mark } from "../Icon";

export default function SignIn({ configured, problem }: { configured: boolean; problem: string }) {
  return (
    <main className="gate">
      <section className="glass card">
        <Mark />
        <h1>NEXUS</h1>
        <p className="muted">Sign in to open your notification workspace.</p>
        {problem && (
          <p role="alert" className="note bad">
            {problem}
          </p>
        )}
        {configured ? (
          <form method="post" action="/api/google/login">
            <button>Sign in with Google</button>
          </form>
        ) : (
          <p role="alert" className="note bad">
            Sign-in is required but not fully configured on this server.
          </p>
        )}
        <a className="note" href="/privacy">
          Privacy
        </a>
      </section>
    </main>
  );
}
