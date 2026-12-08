export const metadata = { title: "NEXUS · Privacy" };
export default function Privacy() {
  return (
    <main className="gate">
      <article className="glass card legal">
        <h1>Privacy</h1>
        <p>NEXUS is a self-hosted notification inbox. The person running this server controls its data.</p>
        <h2>Google account</h2>
        <p>
          Signing in shares your email address with this server, kept in an encrypted cookie for up to eight hours.
          Connecting Gmail is a separate, optional step with read-only access. The server reads inbox counts and the
          sender, subject and labels of recent messages to show and rank them. It does not request message bodies,
          send mail, or store mail data. The access token stays in an encrypted cookie for under an hour.
        </p>
        <h2>Your phone</h2>
        <p>
          Notifications are processed on the phone. Pairing shares only category totals, encrypted with a key this
          server never receives. A pairing expires after a day.
        </p>
        <h2>Your choices</h2>
        <p>
          Disconnect Gmail or sign out under Settings, remove access at myaccount.google.com/permissions, and revoke a
          pairing at any time. NEXUS uses no advertising or tracking services, and Google data is not sold or shared.
          NEXUS&rsquo;s use of information received from Google APIs adheres to the Google API Services User Data Policy,
          including the Limited Use requirements.
        </p>
        <a className="note" href="/">
          Back to NEXUS
        </a>
      </article>
    </main>
  );
}
