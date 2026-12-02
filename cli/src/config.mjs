import { readFile, writeFile, mkdir } from "node:fs/promises";
import { homedir } from "node:os";
import path from "node:path";

const CONFIG_DIR = path.join(homedir(), ".ratvic");
const CONFIG_FILE = path.join(CONFIG_DIR, "config.json");

const DEFAULTS = {
  baseUrl: process.env.RATVIC_BASE_URL || "http://localhost:8080",
  accessToken: null,
  refreshCookie: null,
  email: null,
  model: "auto",
};

export async function loadConfig() {
  try {
    const raw = await readFile(CONFIG_FILE, "utf8");
    return { ...DEFAULTS, ...JSON.parse(raw) };
  } catch {
    return { ...DEFAULTS };
  }
}

export async function saveConfig(config) {
  await mkdir(CONFIG_DIR, { recursive: true });
  await writeFile(CONFIG_FILE, JSON.stringify(config, null, 2), { mode: 0o600 });
}

export async function clearSession(config) {
  const next = { ...config, accessToken: null, refreshCookie: null, email: null };
  await saveConfig(next);
  return next;
}

export function configPath() {
  return CONFIG_FILE;
}

export function maskToken(token) {
  if (!token) return "none";
  return `${token.slice(0, 6)}…${token.slice(-4)} (${token.length} chars)`;
}
