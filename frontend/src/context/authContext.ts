import { createContext } from "react";
import type { UserResponse } from "../api/auth";

export interface AuthValue {
  /** The signed-in account, or null when nobody is signed in. */
  user: UserResponse | null;
  signIn: (user: UserResponse) => void;
  signOut: () => void;
}

export const AuthContext = createContext<AuthValue | null>(null);
