import { useState } from 'react';
import { Link } from 'react-router-dom';
import AuthCard from '../components/AuthCard.jsx';
import Field from '../components/Field.jsx';
import { ErrorNotice } from '../components/Notice.jsx';
import { useSession } from '../session.jsx';

export default function RegisterPage() {
  const { register } = useSession();
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const fields = error?.fields ?? {};

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await register(Object.fromEntries(new FormData(event.target)));
    } catch (failure) {
      setError(failure);
      setBusy(false);
    }
  }

  return (
    <AuthCard title="Open a wallet">
      <form onSubmit={submit} noValidate>
        <ErrorNotice error={error} />
        <Field label="Full name" name="fullName" autoComplete="name" error={fields.fullName} data-testid="full-name" />
        <Field label="Email" name="email" type="email" autoComplete="username" error={fields.email}
          data-testid="email" />
        <Field label="Password" name="password" type="password" autoComplete="new-password" error={fields.password}
          hint="Use 10 characters or more." data-testid="password" />
        <button type="submit" disabled={busy} data-testid="submit">Open wallet</button>
      </form>
      <p>Already have one? <Link to="/login">Sign in</Link></p>
    </AuthCard>
  );
}
