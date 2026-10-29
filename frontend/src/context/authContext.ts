import { createContext } from "react";
import type { UserResponse } from "../api/auth";

export type AuthStage = "PENDING" | "GUEST" | "USER" | "ADMIN";

export interface AuthValue {
  /** The signed-in account, or null when nobody is signed in. */
  user: UserResponse | null;
  /** True while the initial /api/auth/me check is still in flight with no cached user. */
  loading?: boolean;
  /** High-level auth stage ("PENDING" | "GUEST" | "USER" | "ADMIN"). */
  stage?: AuthStage;
  signIn: (user: UserResponse) => void;
  /** Ends the session server-side as well as in this tab. */
  signOut: () => Promise<void>;
}

export const AuthContext = createContext<AuthValue | null>(null);
