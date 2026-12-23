import { useState } from 'react';
import { Link } from 'react-router-dom';
import AuthCard from '../components/AuthCard.jsx';
import Field from '../components/Field.jsx';
import { ErrorNotice } from '../components/Notice.jsx';
import { useSession } from '../session.jsx';

export default function LoginPage() {
  const { login } = useSession();
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await login(Object.fromEntries(new FormData(event.target)));
    } catch (failure) {
      setError(failure);
      setBusy(false);
    }
  }

  return (
    <AuthCard title="Sign in">
      <form onSubmit={submit}>
        <ErrorNotice error={error} />
        <Field label="Email" name="email" type="email" autoComplete="username" required data-testid="email" />
        <Field label="Password" name="password" type="password" autoComplete="current-password" required
          data-testid="password" />
        <button type="submit" disabled={busy} data-testid="submit">Sign in</button>
      </form>
      <p>New here? <Link to="/register">Open a wallet</Link></p>
    </AuthCard>
  );
}
