import { useCallback, useEffect, useState } from 'react';
import { api } from './api.js';

/** Loads a path and reloads when it changes. Old data stays visible while new data is on its way. */
export function useApi(path) {
  const [state, setState] = useState({ data: null, error: null });
  const [version, setVersion] = useState(0);

  useEffect(() => {
    let current = true;
    api(path).then(
      (data) => current && setState({ data, error: null }),
      (error) => current && setState((previous) => ({ ...previous, error })),
    );
    return () => {
      current = false;
    };
  }, [path, version]);

  const reload = useCallback(() => setVersion((value) => value + 1), []);
  return { ...state, reload };
}
