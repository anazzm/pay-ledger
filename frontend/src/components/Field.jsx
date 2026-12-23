import { useId } from 'react';

/** A labelled input whose hint and error are announced by screen readers. */
export default function Field({ label, error, hint, ...input }) {
  const id = useId();
  const describedBy = error ? `${id}-error` : hint ? `${id}-hint` : undefined;
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <input id={id} aria-invalid={Boolean(error)} aria-describedby={describedBy} {...input} />
      {error && <p className="field-error" id={`${id}-error`}>{error}</p>}
      {!error && hint && <p className="hint" id={`${id}-hint`}>{hint}</p>}
    </div>
  );
}
