export function ErrorNotice({ error }) {
  if (!error) return null;
  return <p className="notice bad" role="alert" data-testid="error" data-code={error.code}>{error.message}</p>;
}

export function SuccessNotice({ children }) {
  if (!children) return null;
  return <p className="notice good" role="status" data-testid="success">{children}</p>;
}
