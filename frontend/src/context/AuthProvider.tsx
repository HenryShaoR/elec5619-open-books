import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import { AuthContext, type AuthValue } from "./authContext";
import { logout, me, type UserResponse } from "../api/auth";
import { useCart } from "../hooks/useCart";

const STORAGE_KEY = "openbook.user";

/**
 * Remembers who signed in, so a page reload does not drop them back out.
 *
 * The session itself lives in Redis behind an HttpOnly cookie the browser
 * cannot read, so what is kept here is only a copy of the account for the
 * first paint. The server is the authority: on mount this asks /api/auth/me
 * who the cookie belongs to, and an hour of inactivity ends the session
 * whatever localStorage still remembers.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserResponse | null>(readStoredUser);
  const { clear } = useCart();

  // Reconcile the remembered account against the session that actually
  // exists. Runs once on mount; every later request slides the expiry out.
  useEffect(() => {
    let cancelled = false;

    const settle = (account: UserResponse | null) => {
      if (cancelled) return;
      setUser(account);
      write(account);
    };

    me()
      .then(settle)
      .catch(() => settle(null));

    return () => {
      cancelled = true;
    };
  }, []);

  const signIn = useCallback((account: UserResponse) => {
    setUser(account);
    write(account);
  }, []);

  const signOut = useCallback(async () => {
    try {
      clear();
      localStorage.clear();
      await logout();
    } catch {
      // The network call failing does not keep this tab signed in; the cookie
      // decides what happens on the next reload.
    } finally {
      setUser(null);
      write(null);
    }
  }, [clear]);

  const value = useMemo<AuthValue>(
    () => ({ user, signIn, signOut }),
    [user, signIn, signOut],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

function readStoredUser(): UserResponse | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as UserResponse) : null;
  } catch {
    // Private browsing, or a value left by an older build. Start signed out.
    return null;
  }
}

function write(account: UserResponse | null) {
  try {
    if (account) localStorage.setItem(STORAGE_KEY, JSON.stringify(account));
    else localStorage.removeItem(STORAGE_KEY);
  } catch {
    // Storage being unavailable only costs us the first paint; not fatal.
  }
}
