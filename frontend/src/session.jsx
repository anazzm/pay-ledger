import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import * as api from './api.js';

const SessionContext = createContext(null);

export function SessionProvider({ children }) {
  // undefined: still checking for an existing session. null: signed out.
  const [user, setUser] = useState(undefined);

  useEffect(() => {
    api.refresh().then(setUser, () => setUser(null));
  }, []);

  const login = useCallback(async (credentials) => setUser(await api.login(credentials)), []);
  const register = useCallback(async (details) => setUser(await api.register(details)), []);
  const logout = useCallback(async () => {
    try {
      await api.logout();
    } finally {
      setUser(null);
    }
  }, []);

  const value = useMemo(() => ({ user, login, register, logout }), [user, login, register, logout]);
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export const useSession = () => useContext(SessionContext);
