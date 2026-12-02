#!/usr/bin/env node
import { createInterface } from "node:readline/promises";
import { stdin, stdout, argv, exit } from "node:process";
import { loadConfig, saveConfig, clearSession, configPath, maskToken } from "../src/config.mjs";
import { RatvicClient, RatvicError } from "../src/client.mjs";
import { renderMarkdown, formatSources, paint, spinner } from "../src/render.mjs";

const HELP = `
${paint("ratvic", "bold")} — terminal client for Ratvic

Usage:
  ratvic login                       sign in and store the session
  ratvic logout                      clear the stored session
  ratvic ask "<question>" [options]  grounded web search with citations
  ratvic chat [options]              interactive chat (streaming)
  ratvic export <conversationId> [--format pdf|docx|pptx|html]
  ratvic tools                       list the available tools
  ratvic config                      show the current configuration

Options:
  --model <key>      model key or "auto" (default: auto)
  --web              ground the turn in live web results (chat)
  --new              start a new conversation (chat)
  --json             print raw JSON instead of rendered text
  --base-url <url>   API base URL (default: ${"http://localhost:8080"})

Environment:
  RATVIC_BASE_URL    overrides the API base URL
  NO_COLOR           disables colour output
`;

function parseArgs(args) {
  const options = { _: [] };
  for (let i = 0; i < args.length; i++) {
    const arg = args[i];
    if (arg === "--model") options.model = args[++i];
    else if (arg === "--base-url") options.baseUrl = args[++i];
    else if (arg === "--format") options.format = args[++i];
    else if (arg === "--web") options.web = true;
    else if (arg === "--new") options.newConversation = true;
    else if (arg === "--json") options.json = true;
    else if (arg === "-h" || arg === "--help") options.help = true;
    else options._.push(arg);
  }
  return options;
}

async function prompt(question) {
  const rl = createInterface({ input: stdin, output: stdout });
  const answer = await rl.question(question);
  rl.close();
  return answer.trim();
}

async function promptSecret(question) {
  if (!stdin.isTTY) return prompt(question);
  return new Promise((resolve) => {
    stdout.write(question);
    stdin.setRawMode(true);
    stdin.resume();
    stdin.setEncoding("utf8");
    let value = "";
    const onData = (char) => {
      if (char === "\r" || char === "\n") {
        stdin.setRawMode(false);
        stdin.pause();
        stdin.removeListener("data", onData);
        stdout.write("\n");
        resolve(value);
      } else if (char === "\u0003") {
        stdout.write("\n");
        exit(130);
      } else if (char === "\u007f") {
        value = value.slice(0, -1);
      } else {
        value += char;
      }
    };
    stdin.on("data", onData);
  });
}

async function requireSession(config) {
  const client = new RatvicClient(config, { onSessionChange: saveConfig });
  if (!config.accessToken) {
    if (config.refreshCookie && (await client.refresh())) return client;
    throw new RatvicError(401, "UNAUTHORIZED", "Not signed in. Run `ratvic login` first.");
  }
  return client;
}

async function commandLogin(config) {
  const email = await prompt("Email: ");
  const password = await promptSecret("Password: ");
  const client = new RatvicClient(config, { onSessionChange: saveConfig });
  const user = await client.login(email, password);
  console.log(`${paint("Signed in", "green")} as ${user.displayName} <${user.email}>`);
}

async function commandLogout(config) {
  await clearSession(config);
  console.log("Signed out.");
}

async function commandTools(config) {
  const client = await requireSession(config);
  const tools = await client.request("/api/v1/tools");
  for (const tool of tools) {
    console.log(`${paint(tool.name.padEnd(18), "cyan")} ${paint(tool.category.toLowerCase().padEnd(9), "dim")} ${tool.description}`);
  }
}

async function commandConfig(config) {
  console.log(`${paint("config file", "dim")}  ${configPath()}`);
  console.log(`${paint("base url", "dim")}     ${config.baseUrl}`);
  console.log(`${paint("email", "dim")}        ${config.email ?? "not signed in"}`);
  console.log(`${paint("token", "dim")}        ${maskToken(config.accessToken)}`);
  console.log(`${paint("model", "dim")}        ${config.model}`);
}

async function commandAsk(config, options) {
  const query = options._.join(" ").trim();
  if (!query) throw new RatvicError(400, "BAD_REQUEST", 'Usage: ratvic ask "your question"');
  const client = await requireSession(config);
  const model = options.model ?? config.model ?? "auto";

  let answer = "";
  let sources = [];
  const stop = spinner("searching the web");
  await client.stream("/api/v1/search/stream", { query, modelKey: model }, {
    search_start: (data) => {
      sources = data.sources ?? [];
      stop();
      if (!options.json) {
        console.log(paint(query, "bold"));
        console.log(paint(`${sources.length} sources via ${data.provider}`, "dim"));
        console.log("");
      }
    },
    delta: (data) => {
      answer += data.text ?? "";
      if (!options.json) stdout.write(data.text ?? "");
    },
    done: () => {},
    error: (data) => {
      stop();
      throw new RatvicError(502, data.code ?? "PROVIDER_ERROR", data.message ?? "Search failed.");
    },
  });
  stop();
  if (options.json) {
    console.log(JSON.stringify({ query, answer, sources }, null, 2));
    return;
  }
  console.log("\n");
  if (sources.length) console.log(formatSources(sources));
}

async function commandExport(config, options) {
  const conversationId = options._[0];
  if (!conversationId) throw new RatvicError(400, "BAD_REQUEST", "Usage: ratvic export <conversationId>");
  const client = await requireSession(config);
  const format = options.format ?? "pdf";
  const artifact = await client.request(
    `/api/v1/chat/conversations/${conversationId}/export?format=${encodeURIComponent(format)}`,
    { method: "POST" },
  );
  console.log(`${paint("Created", "green")} ${artifact.fileName} (${artifact.sizeBytes} bytes)`);
  console.log(`${paint("Open", "dim")} ${config.baseUrl}${artifact.contentUrl}`);
}

async function commandChat(config, options) {
  const client = await requireSession(config);
  const model = options.model ?? config.model ?? "auto";
  let web = Boolean(options.web);
  let conversationId = null;

  const startConversation = async () => {
    const conversation = await client.request("/api/v1/chat/conversations", {
      method: "POST",
      body: { title: "New chat", modelKey: model === "auto" ? undefined : model },
    });
    conversationId = conversation.id;
    return conversation;
  };

  if (!options.newConversation) {
    const existing = await client.request("/api/v1/chat/conversations?size=1");
    conversationId = existing?.[0]?.id ?? null;
  }
  if (!conversationId) await startConversation();

  console.log(paint(`Ratvic chat · model ${model} · web ${web ? "on" : "off"}`, "dim"));
  console.log(paint("Commands: /new /web /model <key> /file <pdf|docx|pptx|html> /exit", "dim"));

  const rl = createInterface({ input: stdin, output: stdout, prompt: paint("you › ", "cyan") });
  rl.prompt();

  for await (const line of rl) {
    const input = line.trim();
    if (!input) {
      rl.prompt();
      continue;
    }
    if (input === "/exit" || input === "/quit") break;
    if (input === "/new") {
      await startConversation();
      console.log(paint("Started a new conversation.", "dim"));
      rl.prompt();
      continue;
    }
    if (input === "/web") {
      web = !web;
      console.log(paint(`Web grounding ${web ? "on" : "off"}.`, "dim"));
      rl.prompt();
      continue;
    }
    if (input.startsWith("/model ")) {
      console.log(paint(`Model set to ${input.slice(7).trim()} for the next turn.`, "dim"));
      rl.prompt();
      continue;
    }
    if (input.startsWith("/file ")) {
      const format = input.slice(6).trim() || "pdf";
      try {
        const artifact = await client.request(
          `/api/v1/chat/conversations/${conversationId}/export?format=${encodeURIComponent(format)}`,
          { method: "POST" },
        );
        console.log(`${paint("Created", "green")} ${artifact.fileName}`);
        console.log(`${paint("Open", "dim")} ${config.baseUrl}${artifact.contentUrl}`);
      } catch (error) {
        console.log(paint(error.message, "red"));
      }
      rl.prompt();
      continue;
    }

    const stop = spinner("thinking");
    let first = true;
    let sources = [];
    try {
      await client.stream(`/api/v1/chat/conversations/${conversationId}/stream`,
        { content: input, modelKey: model, webSearch: web }, {
          message_start: () => stop(),
          sources: (data) => {
            sources = data.sources ?? [];
          },
          delta: (data) => {
            if (first) {
              process.stdout.write(paint("ratvic › ", "green"));
              first = false;
            }
            process.stdout.write(data.text ?? "");
          },
          done: () => {},
          error: (data) => {
            throw new RatvicError(502, data.code ?? "PROVIDER_ERROR", data.message ?? "The turn failed.");
          },
        });
    } catch (error) {
      stop();
      console.log(paint(`\n${error.message}`, "red"));
    }
    stop();
    if (sources.length) console.log(`\n${formatSources(sources)}`);
    console.log("");
    rl.prompt();
  }
  rl.close();
}

async function main() {
  const options = parseArgs(argv.slice(2));
  const command = options._.shift() ?? "help";
  if (options.help || command === "help") {
    console.log(HELP);
    return;
  }
  const config = await loadConfig();
  if (options.baseUrl) {
    config.baseUrl = options.baseUrl;
    await saveConfig(config);
  }
  if (options.model) {
    config.model = options.model;
    await saveConfig(config);
  }

  switch (command) {
    case "login":
      return commandLogin(config);
    case "logout":
      return commandLogout(config);
    case "ask":
      return commandAsk(config, options);
    case "chat":
      return commandChat(config, options);
    case "export":
      return commandExport(config, options);
    case "tools":
      return commandTools(config);
    case "config":
      return commandConfig(config);
    default:
      console.log(paint(`Unknown command: ${command}`, "red"));
      console.log(HELP);
      exit(1);
  }
}

main().catch((error) => {
  const message = error instanceof RatvicError ? error.message : String(error?.message ?? error);
  console.error(paint(message, "red"));
  if (error instanceof RatvicError && error.code === "UNAUTHORIZED") {
    console.error(paint("Run `ratvic login` to authenticate.", "dim"));
  }
  exit(1);
});
