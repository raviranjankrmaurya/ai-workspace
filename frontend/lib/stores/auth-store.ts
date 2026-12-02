import { create } from "zustand";
import type { AuthSession, User } from "../types";

type AuthStatus = "loading" | "authenticated" | "anonymous";

interface AuthState {
  accessToken: string | null;
  user: User | null;
  status: AuthStatus;
  setSession: (session: AuthSession) => void;
  setUser: (user: User) => void;
  setStatus: (status: AuthStatus) => void;
  clear: () => void;
}

export const useAuthStore = create<AuthState>((set) => ({
  accessToken: null,
  user: null,
  status: "loading",
  setSession: (session) =>
    set({ accessToken: session.accessToken, user: session.user, status: "authenticated" }),
  setUser: (user) => set({ user }),
  setStatus: (status) => set({ status }),
  clear: () => set({ accessToken: null, user: null, status: "anonymous" }),
}));
