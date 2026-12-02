import { create } from "zustand";

export type Theme = "light" | "dark" | "system";

interface UiState {
  theme: Theme;
  sidebarOpen: boolean;
  incognito: boolean;
  setTheme: (theme: Theme) => void;
  toggleSidebar: (open?: boolean) => void;
  setIncognito: (enabled: boolean) => void;
}

const STORAGE_KEY = "aw-theme";

function readStoredTheme(): Theme {
  if (typeof window === "undefined") return "system";
  const stored = window.localStorage.getItem(STORAGE_KEY);
  return stored === "light" || stored === "dark" || stored === "system" ? stored : "system";
}

export function applyTheme(theme: Theme) {
  if (typeof document === "undefined") return;
  const prefersDark = window.matchMedia("(prefers-color-scheme: dark)").matches;
  const dark = theme === "dark" || (theme === "system" && prefersDark);
  document.documentElement.classList.toggle("dark", dark);
  window.localStorage.setItem(STORAGE_KEY, theme);
}

function readStoredIncognito(): boolean {
  if (typeof window === "undefined") return false;
  return window.localStorage.getItem("ratvic-incognito") === "true";
}

export const useUiStore = create<UiState>((set) => ({
  theme: readStoredTheme(),
  sidebarOpen: false,
  incognito: readStoredIncognito(),
  setIncognito: (enabled) => {
    if (typeof window !== "undefined") {
      window.localStorage.setItem("ratvic-incognito", String(enabled));
    }
    set({ incognito: enabled });
  },
  setTheme: (theme) => {
    applyTheme(theme);
    set({ theme });
  },
  toggleSidebar: (open) =>
    set((state) => ({ sidebarOpen: open === undefined ? !state.sidebarOpen : open })),
}));
