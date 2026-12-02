# Architecture

## 1. Shape of the system

A modular monolith with one deployable API and one deployable frontend. Modules are separated by
package and by dependency direction, not by network hops.

```
Browser (Next.js 15)
   │  JSON + SSE over HTTPS, Bearer access token, HttpOnly refresh cookie
   ▼
Spring Boot 3.3 API
   ├── auth / user          identity, tokens, profile
   ├── conversation         unified history model
   ├── message              transcripts and message state
   ├── model                catalog of models (DB-driven) + availability
   ├── provider             AI provider adapters (OpenAI-compatible, Anthropic, Gemini)
   ├── orchestration        chat flow, streaming, auto routing
   ├── search               search adapters, sessions, results, grounded answers
   ├── citations            marker extraction + citation persistence
   ├── tools                Tool interface, registry, runner, one file per tool
   ├── artifacts            generated documents, storage seam, viewers, export
   ├── cache                Redis or in-process JSON cache
   ├── usage / admin        token summary, provider configuration health
   └── common / config      envelope, errors, SSE helper, typed configuration
   │
   ├── PostgreSQL (JPA + Flyway)
   └── Redis (optional: shared rate limiting)
```

Dependency rules:

- `provider` depends on `config` only. Nothing above it knows a provider's wire format.
- `search` depends on `provider` for answer generation and on its own `search.provider` package for
  retrieval; the two are separate interfaces.
- `orchestration` and `search` own the flows; controllers only translate HTTP to a service call.
- `conversation` and `message` are storage-facing and know nothing about AI.

## 2. Why this shape

- **Modular monolith first.** One transaction boundary, one deployment, one migration stream. The brief
  asked for no unnecessary microservices; a separate worker is only justified when document processing
  arrives.
- **Database-driven model catalog.** Model IDs, context windows, costs and tiers live in
  `model_configurations`, so adding a model is a migration (or a row), not a code change.
- **Direct provider adapters instead of an AI framework.** The wire protocols are small and stable, and
  the adapters need precise control over SSE framing, timeouts and error mapping. This avoids a large
  dependency whose abstractions would still leak provider-specific behaviour. The `AiProvider` interface
  is the seam if a framework is adopted later.

## 3. Chat request flow

```
POST /api/v1/chat/conversations/{id}/stream
  1. ConversationService.requireOwned(userId, id, AI_CHAT)      ownership + type check
  2. AutoModelSelector.select(...) when modelKey is "auto"       tier heuristic
  3. ModelCatalogService.requireModel(modelKey)                  DB lookup + credential check
  4. persist user message, retitle conversation on first turn
  5. persist assistant message with status=STREAMING
  6. build prompt from the last N messages
  7. return SseEmitter, work runs on the streamingExecutor pool
  8. provider.stream(request) → ProviderChunk flux
       each delta  → append to buffer, send `delta`
       terminal    → persist content + tokens, status=COMPLETE, send `done`
       error       → persist partial content, status=FAILED, send `error`
  9. client disconnect → subscription disposed, message marked failed with the partial text
```

Database work never happens inside the reactive subscription; terminal writes go through
`MessageService` transactional methods. `SseEmitter` is used rather than a reactive controller so the
same request thread model as the rest of the MVC stack applies.

**Edit and regenerate**

- `PATCH /chat/messages/{id}` updates a user message in place (assistant messages are rejected).
- `POST /chat/messages/{id}/continue` deletes everything after that user message, creates a new
  assistant placeholder and streams a fresh answer.
- `POST /chat/messages/{id}/regenerate` deletes the assistant message, keeps the prompt history up to
  the preceding user turn, and streams a replacement.

## 4. Search request flow

```
POST /api/v1/search/stream
  1. SearchProviderRegistry.requireProvider()        configured provider or 503
  2. provider.search(query)                          real HTTP call, 30s ceiling
  3. normalize: drop non-http URLs, truncate snippets, derive domain + favicon
  4. persist: conversation(AI_SEARCH) + search_session + user message + search_results
  5. record tool_execution (web_search, SUCCESS/FAILED, latency)
  6. build a numbered source prompt and create the assistant message
  7. stream the answer; `search_start` carries sources and related questions up front
  8. on completion: extract [n] markers, persist citations, mark session COMPLETED
```

Citations are stored rows (`citations.message_id`, `search_result_id`, `marker_index`), not text
blobs, so a saved search can re-render its source mapping after a reload. Markers pointing at sources
that do not exist are ignored — nothing is invented to fill a gap.

## 4b. Grounded chat (search inside a turn)

```
POST /chat/conversations/{id}/stream  { "content": "...", "webSearch": true }
  1. persist the user message
  2. ToolRunner.execute("web_search", ...)          cached per query, audited in tool_executions
  3. SearchSessionService.startForMessage(...)      session + results tied to the chat conversation
  4. system prompt becomes the numbered source list; the model must cite [n]
  5. SSE: message_start → sources → delta… → done(citations)
  6. citations persisted against the assistant message so a reload keeps the mapping
```

Grounding is a per-turn decision from the client, not model-driven function calling: the contract stays
predictable, latency stays bounded and the user sees sources before the first token.

## 4c. Tools and artifacts

```
tools/                     one file per capability
  Tool              name, description, category, JSON Schema, execute
  ToolRegistry      name → tool, catalog for UI/CLI
  ToolRunner        audit row, error mapping, latency
  Web/Image/Video/NewsSearchTool   provider verticals + result cache
  WebPageFetchTool  jsoup extraction behind an SSRF guard
  PdfExtractTool    PDFBox text extraction
  DocumentRenderTool  PDF/DOCX/PPTX/HTML rendering → artifact

artifacts/
  Artifact          row: kind, title, mime, size, storageKey, previewHtml
  StorageService    local disk now, S3-compatible later
  ArtifactLinkSigner  HMAC tokens so media tags can load bytes without headers
  document/         Html/Pdf/Docx/Pptx renderers + MarkdownDocumentParser
  ConversationExportService  "turn this answer into a document"
```

Rendering happens on the server, so the browser needs no Office runtime: Office files always get an HTML
preview generated from the same document model, and PDF/HTML/image/video render natively.

## 4d. Cache

| Key | TTL | Invalidated by |
|---|---|---|
| `models:all:v2`, `models:available:v2` | 300 s | version bump |
| `providers:v2` | 300 s | version bump |
| `tool:<tool>:<provider>:<query hash>` | 600 s | TTL |
| `usage:<userId>` | 30 s | TTL |

`CacheService` has two implementations chosen by `CACHE_REDIS_ENABLED`; both store JSON so behaviour is
identical. Redis failures degrade to a cache miss, never to a request failure.

## 5. Data model

```
users ──< refresh_tokens
users ──< conversations ──< messages ──< citations >── search_results >── search_sessions
users ──< search_sessions                     conversations ──< tool_executions
model_providers ──< model_configurations
```

| Table | Notes |
|---|---|
| `users` | UUID id, unique lower-case email, BCrypt hash, role, default model, theme |
| `refresh_tokens` | SHA-256 hash of the token only, expiry, revoked flag |
| `model_providers` | `provider_key` matches the adapter key and config block |
| `model_configurations` | model key, context window, costs, tier, capabilities, default flag |
| `conversations` | `conversation_type` in (`AI_CHAT`, `AI_SEARCH`), title, model key, timestamps |
| `messages` | role, `text` content, status (`STREAMING`/`COMPLETE`/`FAILED`), token counts, error |
| `search_sessions` | one per search conversation (unique), query, provider, status, latency, related questions |
| `search_results` | position (unique per session), title, url, domain, snippet, favicon, retrieved_at |
| `citations` | unique `(message_id, search_result_id, marker_index)` |
| `tool_executions` | tool name, status, latency, input/output summaries; conversation optional (CLI calls) |
| `artifacts` | generated documents: kind, title, mime, size, storage key, HTML preview |

Deletes cascade from the conversation down (DB-level `on delete cascade`), so deleting a chat or a
search removes its messages, sessions, results, citations and tool records in one statement.

Indexes exist on `(user_id, conversation_type, updated_at desc)`, `(user_id, updated_at desc)`,
`(conversation_id, created_at)`, `(search_session_id, position)` and `citations(message_id)`.

## 6. Provider abstraction

```java
public interface AiProvider {
    String key();
    String displayName();
    boolean isConfigured();
    Flux<ProviderChunk> stream(ChatCompletionRequest request);
    default Mono<ProviderResult> complete(ChatCompletionRequest request) { ... }
}
```

| Adapter | Providers | Notes |
|---|---|---|
| `OpenAiCompatibleProvider` | OpenAI, DeepSeek, xAI, Mistral, Groq | `/chat/completions`, `stream_options.include_usage` |
| `AnthropicProvider` | Anthropic | `/v1/messages`, `content_block_delta`, `message_delta` |
| `GeminiProvider` | Google Gemini | `:streamGenerateContent?alt=sse`, `usageMetadata` |

`ProviderChunk` carries text, token counts, finish reason and a terminal flag, so orchestration code is
identical for every provider. Errors become `ProviderException` (HTTP 502) or
`ProviderNotConfiguredException` (HTTP 503) with actionable messages.

`SearchProvider` mirrors this for retrieval (`TavilySearchProvider`, `BraveSearchProvider`,
`SerperSearchProvider`) and returns normalized `SearchResultItem`s.

## 7. Security

- BCrypt (cost 12) password hashing; login always performs a hash comparison to avoid a timing oracle.
- 15-minute JWT access tokens (HS256, secret ≥ 32 bytes enforced at startup).
- Refresh tokens are 256-bit random values, stored only as SHA-256 hashes, rotated on every refresh,
  delivered in an HttpOnly `SameSite=Lax` cookie scoped to `/api/v1/auth`.
- Stateless security context; a JSON entry point and access-denied handler keep error shapes consistent.
- Every user-owned read/write resolves through `requireOwned(...)`; cross-user access returns 404.
- Conversation type is validated per endpoint, so a search conversation is not readable through the
  chat API.
- Request bodies are validated with Jakarta Bean Validation; unknown fields fail to bind.
- Fixed-window rate limits: auth 20/min, chat 60/min, search 20/min (configurable, Redis optional).
- Secrets never leave the backend; provider status endpoints expose booleans only.
- Logging avoids bodies and credentials; unexpected exceptions log a stack trace server-side and return
  a generic message to the client.

## 8. Frontend architecture

- **App Router** with route groups: `(auth)` for login/register, `(app)` for the workspace shell.
- **TanStack Query** owns server state (models, histories, conversation detail, usage); **Zustand**
  holds only cross-cutting client state (auth session, theme, sidebar).
- **Same-origin API proxy**: `app/api/[...path]/route.ts` forwards `/api/*` to `BACKEND_INTERNAL_URL`,
  streaming the upstream body so SSE passes through unbuffered and copying `Set-Cookie` per header. The
  browser never needs CORS, mixed-content exceptions or a second public port.
- **Centralised API client** (`lib/api/client.ts`): one fetch wrapper, one error type (`ApiError`),
  single-flight token refresh on 401 with one retry, and a transport failure mapped to `NETWORK_ERROR` with
  an actionable message.
- **SSE** (`lib/api/stream.ts`) uses `fetch` + `ReadableStream`, because `EventSource` cannot send an
  `Authorization` header or a POST body. Frames are parsed into `event` / `data` pairs.
- **Forms** use React Hook Form + Zod; the same schemas drive inline validation messages.
- **Design system**: CSS custom properties for colour, one type scale, Tailwind tokens, shadcn-style
  primitives over Radix. Surfaces are flat (hairline borders, tonal steps); controls are pill-shaped.

## 8b. Terminal client

`cli/` is a dependency-free Node client (`ratvic`) with three pieces: `client.mjs` (fetch + token refresh +
streaming), `sse.mjs` (incremental SSE parser, tested for split frames) and `render.mjs` (terminal Markdown).
It talks to the same API as the browser; there is no second code path on the server.

## 9. Extension points

| Need | Where |
|---|---|
| New AI provider | implement `AiProvider`, register in `ProviderRegistry`, add a `model_providers` row |
| New model on an existing provider | insert a `model_configurations` row |
| New search vendor | implement `SearchProvider`, register in `SearchProviderRegistry` |
| Search verticals (images, news, maps) | extend `SearchProviderResult` and add typed endpoints |
| Files (uploads) | `StorageService` already exists; add an upload endpoint + ingestion worker |
| New tool | create one `Tool` implementation, annotate `@Component`, add a test |
| Object storage | implement `StorageService` for S3 and register the bean |
| 1M RPS topology | see [SCALE-1M-RPS.md](SCALE-1M-RPS.md) |
| Shared rate limiting | set `RATE_LIMIT_REDIS_ENABLED=true` with Redis reachable |
