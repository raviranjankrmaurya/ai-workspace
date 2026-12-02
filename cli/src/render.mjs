const ANSI = {
  reset: "\u001b[0m",
  dim: "\u001b[2m",
  bold: "\u001b[1m",
  italic: "\u001b[3m",
  underline: "\u001b[4m",
  cyan: "\u001b[36m",
  green: "\u001b[32m",
  yellow: "\u001b[33m",
  red: "\u001b[31m",
};

const useColour = process.stdout.isTTY && !process.env.NO_COLOR;

export function paint(text, ...styles) {
  if (!useColour) return text;
  return `${styles.map((style) => ANSI[style] ?? "").join("")}${text}${ANSI.reset}`;
}

/** Minimal Markdown renderer for terminals: headings, bullets, inline code, bold and code fences. */
export function renderMarkdown(markdown, width = 88) {
  const lines = String(markdown ?? "").split("\n");
  const out = [];
  let inCode = false;

  for (const line of lines) {
    if (line.trimStart().startsWith("```")) {
      inCode = !inCode;
      out.push(paint(line.trim(), "dim"));
      continue;
    }
    if (inCode) {
      out.push(`  ${line}`);
      continue;
    }
    if (/^#{1,6}\s/.test(line)) {
      out.push(paint(line.replace(/^#+\s*/, ""), "bold", "underline"));
      continue;
    }
    if (/^[-*]\s/.test(line)) {
      out.push(`  • ${inline(line.slice(2))}`);
      continue;
    }
    out.push(inline(line));
  }
  return out.join("\n");
}

function inline(text) {
  return text
    .replace(/`([^`]+)`/g, (_, code) => paint(code, "yellow"))
    .replace(/\*\*([^*]+)\*\*/g, (_, bold) => paint(bold, "bold"))
    .replace(/\[([^\]]+)\]\((https?:[^)]+)\)/g, (_, label, url) => `${label} ${paint(`(${url})`, "dim")}`);
}

export function formatSources(sources = []) {
  if (!sources.length) return "";
  const lines = sources.map((source) => `  ${paint(`[${source.index}]`, "cyan")} ${source.title} ${paint(source.url, "dim")}`);
  return `${paint("Sources", "bold")}\n${lines.join("\n")}`;
}

export function spinner(label) {
  if (!process.stdout.isTTY) {
    process.stdout.write(`${label}\n`);
    return () => {};
  }
  const frames = ["⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏"];
  let index = 0;
  const timer = setInterval(() => {
    process.stdout.write(`\r${paint(frames[index++ % frames.length], "cyan")} ${label}`);
  }, 80);
  return () => {
    clearInterval(timer);
    process.stdout.write("\r\u001b[2K");
  };
}
