# Ratvic

One workspace for AI chat, grounded search, tools and documents.

- **One ask surface** — search and chat in a single box. Pick *Search* to ground the answer in live sources
  with citations, or *Chat* to answer from the model alone; follow-ups stay in the same thread.
- **Incognito** — one toggle: nothing is written to the database, yet answers still cite real sources.
- **Bring your own key** — each user can store a key for a built-in provider *or* for any
  OpenAI-compatible endpoint they name (OpenRouter, Together, Fireworks, vLLM, Ollama, a self-hosted gateway)
  by giving a name, base URL and model id. Keys are encrypted with AES-GCM, only the last four characters are
  shown back, and they are used for that user's requests only.
- **Email verification** — sign-up lands on the code screen: the mail carries both a 6-digit code and a link,
  `POST /auth/verify-email/otp` accepts the code, and resend is rate limited and reports honestly when no mail
  transport is configured.
- **Discover** — live headlines for eight topics, pulled from your search provider with images.
- **Ratvic Chat / Search (detailed views)** — full transcripts, model selection, automatic routing, and the
  image / video / news verticals.
- **Ratvic Tools** — seven capabilities, one Java file each, all callable over HTTP and from the CLI.
- **Ratvic Documents** — turn an answer into a real PDF, Word, PowerPoint or HTML file and open it in the in-chat viewer.
- **Ratvic CLI** — the same streaming chat and search from a terminal (`npx ratvic`).

Java 21 / Spring Boot backend, Next.js 15 frontend, PostgreSQL + Flyway, optional Redis cache and rate
limiting, Docker Compose.

> No fabricated output. Missing provider credentials produce a clear `PROVIDER_NOT_CONFIGURED` error and
> the UI explains what to configure.

---

## 1. What is implemented

### Chat
- Create, list, rename, delete conversations; per-user ownership on every call.
- SSE streaming with `message_start` / `sources` / `delta` / `done` / `error`.
- Manual model choice **and** automatic routing (`modelKey: "auto"`) by a documented tier heuristic.
- **Web grounding toggle** (Perplexity style): the turn retrieves fresh pages, cites them as `[n]`, and the
  citations are stored so a reload keeps the source mapping.
- Edit a user message and regenerate; regenerate any assistant message; stop generation; copy answers.
- Markdown, syntax-highlighted code, per-block copy, token usage per message.
- **Export**: one click turns the latest answer into PDF / DOCX / PPTX / HTML and opens it in the viewer.

### Search
- Web, **Images**, **Videos** and **News** verticals through official search APIs (Tavily, Brave, Serper —
  never SERP scraping).
- Grounded answers with clickable `[n]` citations, source cards (title, domain, favicon, snippet), related
  questions, follow-up queries, independent search history.
- Image results open in a lightbox; video and news render as cards.

### Tools (one file per tool)
| Tool | Purpose |
|---|---|
| `web_search` | ranked web pages with snippets |
| `image_search` | thumbnails plus full-size image URLs |
| `video_search` | video results with thumbnails |
| `news_search` | recent coverage with dates |
| `web_page` | fetch a public page and extract title, description, lead image, readable text |
| `pdf_read` | extract text from a PDF by URL or stored artifact |
| `document_create` | render a PDF / DOCX / PPTX / HTML artifact from a structured spec |

Every call is validated, rate limited, SSRF-guarded and recorded in `tool_executions`.

### Documents and viewers
- Server-side rendering: PDFBox for PDF, Apache POI for DOCX/PPTX, a styled HTML renderer for pages.
- Artifacts stored behind a `StorageService` seam (local disk now, S3-compatible next) with signed,
  expiring links so `<img>`, `<iframe>` and `<video>` can load them without an auth header.
- In-chat viewer with zoom, fit, open-in-new-tab and download; Office files show a server-rendered HTML
  preview; HTML previews are served sandboxed with a strict CSP.

### Platform
- Redis-backed cache with an in-process fallback (model catalog, provider status, search results, usage).
- Redis or in-memory fixed-window rate limiting; per-user token budgets keep prompts small and cheap.
- BCrypt + rotating refresh tokens in an HttpOnly cookie; strict per-user authorisation.
- Light/dark theme, responsive layout, sidebar with separate chat and search history, tool inventory in
  settings.

### Deliberately not implemented
`Research`, `Agents` and `Files` remain navigation-ready pages that state what is planned. Uploads are not
supported yet; documents are generated, not uploaded.

---

## 2. Project structure

```
ratvic/
├── backend/                     Spring Boot modular monolith (com.ratvic)
│   ├── auth/ user/ security/    identity, tokens, rate limiting
│   ├── conversation/ message/   unified history model
│   ├── model/ provider/         catalog + OpenAI-compatible, Anthropic, Gemini adapters
│   ├── orchestration/           chat flow, streaming, routing, token budget, grounding
│   ├── search/ citations/       providers, sessions, results, citations
│   ├── tools/                   Tool interface, registry, runner, one file per tool
│   ├── artifacts/               entity, storage, renderers, viewer links, export
│   ├── cache/ usage/ admin/     Redis cache, token summary, operator health
│   └── common/ config/          envelope, errors, SSE helper, typed config
├── frontend/                    Next.js 15 App Router
│   ├── app/                     (auth), chat, search, settings, coming-soon pages
│   ├── components/              ui primitives, layout, chat, search, artifacts
│   └── lib/                     API client, SSE reader, hooks, stores, types
├── cli/                         `ratvic` terminal client (zero dependencies)
├── docs/                        architecture, API, tools, setup, testing, scale, troubleshooting
├── scripts/free-disk.sh         clears build cache / unused images, keeps volumes
├── docker-compose.yml           postgres + redis + backend + frontend
└── .env.example                 every supported variable
```

No `services/` folder: the brief allows a Python worker only where it adds real value, and nothing here
needs one. No `infrastructure/` folder: each service owns its Dockerfile and Compose is the deployment
manifest.

---

## 3. Quick start

```bash
cp .env.example .env      # set JWT_SECRET and at least one provider key
docker compose up --build
```

If the build stops with `no space left on device`, reclaim the Docker volume first — it keeps your data:

```bash
./scripts/free-disk.sh && docker compose up --build
```

- Frontend http://localhost:3000 · API http://localhost:8080 · Swagger http://localhost:8080/swagger-ui.html

The browser only ever calls its **own origin**: `/api/*` is proxied by a Next route handler to
`BACKEND_INTERNAL_URL` (default `http://backend:8080` inside Compose). That means no CORS setup, no mixed
content, and it works unchanged behind HTTPS previews — just open the forwarded port 3000 and ignore 8080.

The proxy also strips the browser's `Origin`/`Referer` headers: browsers send `Origin` on same-origin POSTs,
and Spring's CORS filter would otherwise reject it (`403 Invalid CORS request`) whenever the page is served
from a host that is not in `CORS_ALLOWED_ORIGINS`.

If something still fails, open **`/diagnose`**: it probes GET and POST from your browser and from the server,
names the failing hop, and distinguishes a CORS rejection from an edge/proxy block.

Local development and the CLI:

```bash
cd backend  && ./mvnw spring-boot:run        # needs DATABASE_URL + JWT_SECRET
cd frontend && npm install && npm run dev
cd cli      && npm install -g .              # then: ratvic login
```

Details: [docs/SETUP.md](docs/SETUP.md).

---

## 4. API surface

`/api/v1` with a `{ "success": true, "data": ... }` envelope.

| Area | Endpoints |
|---|---|
| Auth | `POST /auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout`, `GET /auth/me` |
| Ask | `POST /ask/stream` — unified search/chat turn, optional `incognito` |
| Discover | `GET /discover?topic=…`, `GET /discover/topics` |
| Chat | `POST/GET /chat/conversations`, `GET/PATCH/DELETE /chat/conversations/{id}`, `POST /chat/conversations/{id}/messages`, `POST /chat/conversations/{id}/stream`, `POST /chat/conversations/{id}/export`, `PATCH /chat/messages/{id}`, `POST /chat/messages/{id}/continue`, `POST /chat/messages/{id}/regenerate` |
| Search | `POST /search`, `POST /search/stream`, `GET /search/history`, `GET/DELETE /search/history/{id}`, `GET /search/history/{id}/sources` |
| Tools | `GET /tools`, `POST /tools/{name}` |
| Artifacts | `GET /artifacts`, `GET /artifacts/{id}`, `GET /artifacts/{id}/link`, `GET /artifacts/{id}/content?token=…` |
| Models | `GET /models`, `/models/available`, `/models/providers`, `POST /models/refresh` |
| Conversations | `GET /conversations?type=AI_CHAT\|AI_SEARCH`, `GET/PATCH/DELETE /conversations/{id}` |
| Ops | `GET /usage/summary`, `GET /admin/provider-health` (ADMIN), `/actuator/health` |

Contracts: [docs/API.md](docs/API.md) · tool schemas: [docs/TOOLS.md](docs/TOOLS.md).

---

## 5. Performance and scale

- Model catalog, provider status, search results, Discover feeds and usage are cached (Redis when
  `CACHE_REDIS_ENABLED=true`, in-process otherwise); repeated searches cost one provider call.
- The catalog cache key includes a fingerprint of which provider keys are configured, so adding a key and
  restarting never serves a stale "not configured" list. `POST /api/v1/models/refresh` (and the *Refresh model
  catalog* action in the model menu) forces it immediately.
- Prompts are trimmed to `CHAT_TOKEN_BUDGET` (~4 chars/token) instead of a fixed message count.
- Streaming runs on a dedicated executor; SSE frames are sent per delta with no buffering.
- Rate limits: auth 20/min, chat 60/min, search and tools 20/min, configurable per deployment.

The design for **1M requests per second** (well beyond this monolith) is written up separately:
[docs/SCALE-1M-RPS.md](docs/SCALE-1M-RPS.md). It is a design document, not implemented code.

---

## 6. Tests

```bash
cd backend  && mvn test     # 76 tests
cd frontend && npm test     # 36 tests
cd cli      && npm test     # 7 tests
```

Latest run in this environment:

| Suite | Result |
|---|---|
| Backend `mvn test` | 76 tests, 0 failures, 0 errors |
| Frontend `vitest run` | 36 tests, 0 failures |
| CLI `node --test` | 7 tests, 0 failures |
| Frontend type check + build | clean, 16 routes |
| Flyway on PostgreSQL 16.2 | 3 migrations applied |
| Live API + CLI smoke | register, tools catalog, document generation, signed artifact link, CLI login/tools/models |
| Same-origin `/api` proxy | register 201 + `Set-Cookie`, models 200, SSE stream, PDF export, `application/pdf` bytes |
| `/diagnose` probes | health-check 200 (backend UP), GET+POST unauth → 401 JSON through the proxy |
| CORS regression | proxy POST with a preview `Origin` → 201 + `Set-Cookie` (was `403 Invalid CORS request`) |
| Merged surface | `/api/v1/ask/stream` → sources + citations; incognito writes 0 rows; Discover returns provider headlines with images |

---

## 7. Known limitations

1. **Docker images were not built here** (no daemon in the build environment); Compose is valid YAML only.
2. **No live AI/search provider calls were made** — no keys. Adapters are verified against in-process fake
   servers replaying the real wire formats.
3. **Uploads are not supported.** Documents are generated by Ratvic; you cannot attach a file.
4. **Chat has no function calling.** Grounding is a per-turn toggle; the model does not decide on its own to
   call arbitrary tools.
5. **`web_page` and `pdf_read` refuse private addresses** (SSRF guard), so they cannot read internal URLs.
6. **Office previews are HTML reconstructions** from the same document model, not a rendering of the binary.
7. **Automatic routing is a heuristic**, not a learned router; history trimming is token-estimated.
8. **In-memory cache and rate limits are per instance** unless Redis is enabled.
9. **No OAuth, MFA, password reset or account deletion.**
10. **The 1M RPS design is documentation only**; the shipped system is a single-node modular monolith that
    scales vertically and, with Redis, horizontally to a handful of replicas.

## 8. What needs real credentials

| Capability | Needs |
|---|---|
| Chat answers | one of `OPENAI_API_KEY`, `ANTHROPIC_API_KEY`, `GOOGLE_AI_API_KEY`, `DEEPSEEK_API_KEY`, `XAI_API_KEY`, `MISTRAL_API_KEY`, `GROQ_API_KEY` |
| Search and web-grounded chat | one of `TAVILY_API_KEY`, `BRAVE_SEARCH_API_KEY`, `SERPER_API_KEY` |
| Video search | Brave or Serper (Tavily has no video vertical) |
| Documents, viewers, CLI auth, history | nothing — they work without any provider key |
