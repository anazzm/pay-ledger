import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import Field from '../components/Field.jsx';
import { ErrorNotice } from '../components/Notice.jsx';
import { formatRupees } from '../format.js';

const EMPTY = { toWallet: '', amount: '', note: '' };

/**
 * Three steps: fill in, check, done. The Idempotency-Key is created once per checked payment and reused on
 * every retry, so pressing "Pay" again after a dropped connection can never pay twice.
 */
export default function SendPage() {
  const [form, setForm] = useState(EMPTY);
  const [review, setReview] = useState(null);
  const [receipt, setReceipt] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  async function attempt(action) {
    setBusy(true);
    setError(null);
    try {
      await action();
    } catch (failure) {
      setError(failure);
      if (failure.code === 'VALIDATION_FAILED') setReview(null);
    } finally {
      setBusy(false);
    }
  }

  function check(event) {
    event.preventDefault();
    attempt(async () => {
      const wallet = form.toWallet.trim().toUpperCase();
      const recipient = await api(`/wallets/${encodeURIComponent(wallet)}/recipient`);
      setReview({
        name: recipient.displayName,
        key: crypto.randomUUID(),
        body: { toWallet: wallet, amount: Number(form.amount), note: form.note.trim() || null },
      });
    });
  }

  function pay() {
    attempt(async () => {
      const transfer = await api('/transfers', {
        method: 'POST',
        headers: { 'Idempotency-Key': review.key },
        body: review.body,
      });
      setReceipt({ ...transfer, name: review.name });
    });
  }

  function startAgain() {
    setForm(EMPTY);
    setReview(null);
    setReceipt(null);
  }

  if (receipt) {
    return (
      <section className="slip" data-testid="receipt">
        <h1>Paid {formatRupees(receipt.amount)}</h1>
        <p>{receipt.name} has the money now.</p>
        <dl>
          <dt>To wallet</dt>
          <dd>{receipt.toWallet}</dd>
          <dt>Reference</dt>
          <dd data-testid="reference">{receipt.reference}</dd>
        </dl>
        <div className="actions">
          <Link className="button" to="/wallet">See passbook</Link>
          <button type="button" className="secondary" onClick={startAgain}>Send more</button>
        </div>
      </section>
    );
  }

  if (review) {
    return (
      <section className="slip" data-testid="review">
        <h1>Pay {formatRupees(review.body.amount)} to {review.name}?</h1>
        <ErrorNotice error={error} />
        <dl>
          <dt>To wallet</dt>
          <dd>{review.body.toWallet}</dd>
          {review.body.note && (
            <>
              <dt>Note</dt>
              <dd>{review.body.note}</dd>
            </>
          )}
        </dl>
        <div className="actions">
          <button type="button" onClick={pay} disabled={busy} data-testid="confirm">
            Pay {formatRupees(review.body.amount)}
          </button>
          <button type="button" className="secondary" disabled={busy} onClick={() => setReview(null)}>Change</button>
        </div>
      </section>
    );
  }

  const field = (name) => ({
    name,
    value: form[name],
    error: error?.fields[name],
    onChange: (event) => setForm({ ...form, [name]: event.target.value }),
  });
  return (
    <form className="slip" onSubmit={check}>
      <h1>Send money</h1>
      <ErrorNotice error={error} />
      <Field label="Wallet number" required maxLength={12} autoComplete="off"
        hint="It starts with PL. The other person finds it in their passbook."
        data-testid="to-wallet" {...field('toWallet')} />
      <Field label="Amount in rupees" type="number" inputMode="decimal" min="1" max="100000" step="0.01" required
        data-testid="amount" {...field('amount')} />
      <Field label="Note (optional)" maxLength={140} data-testid="note" {...field('note')} />
      <button type="submit" disabled={busy} data-testid="submit">Check details</button>
    </form>
  );
}
