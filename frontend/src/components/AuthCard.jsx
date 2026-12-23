export default function AuthCard({ title, children }) {
  return (
    <main className="auth">
      <section className="auth-cover">
        <p className="brand">PayLedger</p>
        <p className="auth-line">A wallet that keeps its books like a bank passbook. Every rupee that leaves one
          wallet is written down where it arrives.</p>
      </section>
      <section className="auth-page">
        <h1>{title}</h1>
        {children}
      </section>
    </main>
  );
}
