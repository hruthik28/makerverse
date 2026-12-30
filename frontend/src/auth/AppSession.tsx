import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import type { ReactNode } from 'react';
import { authClient } from '../api/authClient';
import type { AuthUser } from '../api/authClient';

type Session = {
  user: AuthUser | null;
  status: 'checking' | 'account' | 'guest' | 'signed-out' | 'unavailable';
  refresh: () => Promise<void>;
  startGuest: () => void;
  endGuest: () => void;
};

const AppSessionContext = createContext<Session | null>(null);
const guestKey = 'makerverse.guest-browsing';

function guestSelected() {
  try { return sessionStorage.getItem(guestKey) === 'true'; } catch { return false; }
}

function rememberGuest(value: boolean) {
  try {
    if (value) sessionStorage.setItem(guestKey, 'true');
    else sessionStorage.removeItem(guestKey);
  } catch { /* Browsing still works for this mounted application. */ }
}

export function AppSessionProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [status, setStatus] = useState<Session['status']>('checking');
  const refresh = useCallback(async () => {
    try {
      const current = await authClient.session();
      setUser(current);
      if (current) { rememberGuest(false); setStatus('account'); }
      else setStatus(guestSelected() ? 'guest' : 'signed-out');
    } catch { setUser(null); setStatus('unavailable'); }
  }, []);

  useEffect(() => { void refresh(); }, [refresh]);
  function startGuest() { rememberGuest(true); setUser(null); setStatus('guest'); }
  function endGuest() { rememberGuest(false); setStatus('signed-out'); }
  return <AppSessionContext.Provider value={{ user, status, refresh, startGuest, endGuest }}>
    {children}
  </AppSessionContext.Provider>;
}

export function useAppSession() {
  const session = useContext(AppSessionContext);
  if (!session) throw new Error('AppSessionProvider is required');
  return session;
}
