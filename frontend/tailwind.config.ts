import type { Config } from "tailwindcss";

const config: Config = {
  darkMode: ["class"],
  content: ["./app/**/*.{ts,tsx}", "./components/**/*.{ts,tsx}", "./lib/**/*.{ts,tsx}"],
  theme: {
    extend: {
      colors: {
        canvas: "hsl(var(--canvas))",
        surface: "hsl(var(--surface))",
        "surface-muted": "hsl(var(--surface-muted))",
        "surface-raised": "hsl(var(--surface-raised))",
        hairline: "hsl(var(--hairline))",
        ink: "hsl(var(--ink))",
        muted: "hsl(var(--muted-ink))",
        soft: "hsl(var(--soft-ink))",
        accent: {
          DEFAULT: "hsl(var(--accent))",
          muted: "hsl(var(--accent-muted))",
        },
        success: "hsl(var(--success))",
        danger: "hsl(var(--danger))",
        warning: "hsl(var(--warning))",
      },
      borderRadius: {
        pill: "9999px",
        card: "18px",
        panel: "24px",
      },
      fontFamily: {
        sans: ["var(--font-sans)"],
        mono: ["var(--font-mono)"],
      },
      fontSize: {
        display: ["2.5rem", { lineHeight: "1.06", letterSpacing: "-0.022em" }],
        headline: ["1.75rem", { lineHeight: "1.1", letterSpacing: "-0.014em" }],
        title: ["1.125rem", { lineHeight: "1.35", letterSpacing: "-0.006em" }],
        body: ["0.9063rem", { lineHeight: "1.55", letterSpacing: "0.002em" }],
        small: ["0.8125rem", { lineHeight: "1.45", letterSpacing: "0.005em" }],
        caption: ["0.75rem", { lineHeight: "1.4", letterSpacing: "0.008em" }],
      },
      boxShadow: {
        subtle: "0 1px 2px hsl(var(--ink) / 0.04), 0 1px 3px hsl(var(--ink) / 0.03)",
        raised: "0 8px 28px -12px hsl(var(--ink) / 0.18)",
      },
      keyframes: {
        "fade-up": {
          from: { opacity: "0", transform: "translateY(4px)" },
          to: { opacity: "1", transform: "translateY(0)" },
        },
        caret: {
          "0%, 100%": { opacity: "1" },
          "50%": { opacity: "0.15" },
        },
      },
      animation: {
        "fade-up": "fade-up 180ms ease-out",
        caret: "caret 1s step-end infinite",
      },
    },
  },
  plugins: [],
};

export default config;
