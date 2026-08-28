import { useCallback, useMemo, useState, type ReactNode } from "react";
import { AuthContext, type AuthValue } from "./authContext";
import type { UserResponse } from "../api/auth";

const STORAGE_KEY = "folio.user";

/**
 * Remembers who signed in, so a page reload does not drop them back out.
 *
 * What is stored is the account the API already returned, not a credential:
 * editing it in devtools changes what this app draws and nothing the server
 * believes. Once /api/auth/login also hands back a session token, that token
 * belongs here and every API call starts carrying it.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserResponse | null>(readStoredUser);

  const signIn = useCallback((account: UserResponse) => {
    setUser(account);
    write(account);
  }, []);

  const signOut = useCallback(() => {
    setUser(null);
    write(null);
  }, []);

  const value = useMemo<AuthValue>(() => ({ user, signIn, signOut }), [user, signIn, signOut]);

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
    // Storage being unavailable only costs us the reload; not worth failing over.
  }
}
