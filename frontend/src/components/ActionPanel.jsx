import { useEffect, useRef, useState } from 'react';
import Field from './Field.jsx';
import { ErrorNotice } from './Notice.jsx';

/** One staff action at a time: says what will happen, asks for the details, then does it. */
export default function ActionPanel({ title, confirmLabel, fields, onConfirm, onClose }) {
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const form = useRef(null);

  useEffect(() => {
    form.current.querySelector('input').focus();
  }, []);

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await onConfirm(Object.fromEntries(new FormData(event.target)));
    } catch (failure) {
      setError(failure);
      setBusy(false);
    }
  }

  return (
    <form className="panel" onSubmit={submit} ref={form} data-testid="action-panel">
      <h2>{title}</h2>
      <ErrorNotice error={error} />
      <div className="panel-fields">
        {fields.map((field) => (
          <Field key={field.name} {...field} error={error?.fields[field.name]} />
        ))}
      </div>
      <div className="actions">
        <button type="submit" disabled={busy} data-testid="confirm">{confirmLabel}</button>
        <button type="button" className="secondary" onClick={onClose}>Cancel</button>
      </div>
    </form>
  );
}
