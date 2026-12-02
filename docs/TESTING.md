# Testing

## 1. Commands

```bash
cd backend  && mvn test          # unit + integration tests (H2 in PostgreSQL mode)
cd cli      && npm test          # SSE parser + terminal rendering (node --test)
cd backend  && mvn package       # build the executable jar (runs the tests)
cd frontend && npm test          # Vitest + Testing Library
cd frontend && npm run typecheck # tsc --noEmit
cd frontend && npm run build     # production build
```

## 2. Backend suites

| Class | Type | What it proves |
|---|---|---|
| `provider.OpenAiCompatibleProviderTest` | unit, real HTTP | SSE delta parsing, usage capture, `401` → `ProviderException`, unconfigured provider fails loudly |
| `provider.AnthropicProviderTest` | unit, real HTTP | Anthropic event mapping (`content_block_delta`, `message_delta`), auth header |
| `search.provider.SerperSearchProviderTest` | unit, real HTTP | organic results normalized, related searches extracted, API key header |
| `orchestration.AutoModelSelectorTest` | unit | tier routing (long/code → powerful, short → fast), user default wins, unavailable models ignored |
| `citations.CitationServiceTest` | unit | marker extraction order/dedup, empty answers |
| `security.JwtServiceTest` | unit | issue/parse round trip, tampered token rejected, short secret rejected |
| `security.InMemoryRateLimiterTest` | unit | limit enforcement per key and window |
| `conversation.ConversationServiceTest` | `@DataJpaTest` | ownership isolation, type mismatch, title truncation, delete authorization |
| `persistence.ConversationRepositoryTest` | `@DataJpaTest` | type/owner filtering, pagination, counts |
| `integration.AuthFlowIntegrationTest` | `@SpringBootTest` + MockMvc | register/login/me, duplicate email 409, weak password 400, refresh rotation + logout revocation, 401 without token |
| `integration.ConversationOwnershipIntegrationTest` | integration | chat vs search history separation, cross-user 404, rename/delete |
| `integration.ChatStreamingIntegrationTest` | integration + fake provider | end-to-end SSE (`message_start`/`delta`/`done`), persistence of text and tokens, auto title, regenerate, edit + continue, cross-user rejection |
| `integration.ChatConfigurationErrorIntegrationTest` | integration | missing credentials → 503 `PROVIDER_NOT_CONFIGURED` for chat and search; model availability flags |
| `integration.SearchIntegrationTest` | integration + fake providers | grounded answer with sources/citations/related questions, history isolation, sources endpoint, tool execution record, delete, streaming, cross-user 404 |
| `cache.InMemoryCacheServiceTest` | unit | JSON round-trip, TTL expiry, eviction, backend reporting |
| `orchestration.TokenBudgetTest` | unit | newest-first trimming inside the budget, estimation |
| `artifacts.document.DocumentRenderTest` | unit | real PDF (`%PDF`), DOCX/PPTX (zip magic), HTML escaping |
| `artifacts.ArtifactLinkSignerTest` | unit | sign/verify, tampering, expiry, malformed tokens |
| `common.net.UrlGuardTest` | unit | blocks loopback/private/link-local, allows public hosts, fails closed |
| `tools.WebPageFetchToolTest` | unit | title/description/image/text extraction, truncation, SSRF refusal |
| `tools.ImageSearchToolTest` | unit + fake provider | thumbnail and media URLs, cache hit on repeat query |
| `integration.ToolsAndArtifactsIntegrationTest` | integration | tool catalogue, PDF/DOCX/PPTX creation, signed content links, preview variant, owner isolation, unknown tool 400, conversation export |
| `integration.GroundedChatIntegrationTest` | integration + fake providers | `webSearch` turn streams `sources`, persists citations and a search session, records the tool run; ungrounded turns never call search |
| `integration.AskAndIncognitoIntegrationTest` | integration + fake providers | merged `/ask/stream`: SEARCH creates a conversation with citations, CHAT skips retrieval, **incognito writes zero rows** yet still cites, Discover returns provider headlines with images and caches the feed, `POST /models/refresh` returns the fresh catalog |

Result: **76 tests, 0 failures, 0 errors** (`mvn test`, JDK 21, Spring Boot 3.3.5).

### How external APIs are tested without keys

`com.ratvic.support.FakeHttpServer` starts a JDK `HttpServer` on a loopback port and replays the
provider's real wire format (OpenAI-style `data:` frames, Anthropic event frames, Serper JSON). Tests
point the adapter's `base-url` at it, so the production HTTP client, SSE decoding and error handling are
all exercised — only the remote host is replaced. No test asserts against hand-built provider objects.

### Database in tests

`src/test/resources/application-test.yml` uses H2 in PostgreSQL mode with `ddl-auto=create-drop` and
Flyway disabled, so the JPA mapping is validated on every run. Testcontainers is not used because the
build environment has no Docker daemon; the real Flyway migrations were instead applied to a PostgreSQL
16.2 instance during verification (see below).

### Manual verification performed here

- Flyway applied `V1` and `V2` to PostgreSQL 16.2 (`Successfully validated 2 migrations`,
  `Current version of schema "public": 2`).
- Live API smoke run against that database: `/actuator/health` → `UP`, `POST /auth/register` → 201,
  `GET /auth/me` → profile, `GET /models` → 16 seeded models, `GET /models/providers` → all
  `configured: false`, conversation created → 201, streaming without keys → 503
  `PROVIDER_NOT_CONFIGURED`, `POST /search` without keys → 503, `GET /v3/api-docs` → 200.
- Tools and artifacts against that same database: `GET /tools` returned all seven tools,
  `POST /tools/document_create` produced a 920-byte PDF, the signed content URL served
  `application/pdf` with a `%PDF` header, a PPTX preview returned the rendered HTML, and
  `GET /artifacts` listed both files.
- CLI against the live API: login, `GET /tools`, conversation creation, `GET /models` (16) and the
  expected `400 BAD_REQUEST` when exporting a conversation with no answer yet.
- **Same-origin proxy path** (the browser → Next → backend route, reproduced with the standalone server and a
  fake provider): `POST /api/v1/auth/register` → 201 **with `Set-Cookie` forwarded**, `GET /api/v1/models` →
  200 (16 models), conversation creation → 201, SSE stream → `message_start` + deltas + `done`,
  `POST /chat/conversations/{id}/export?format=pdf` → 200, and the signed artifact URL served
  `application/pdf` starting with `%PDF`.
- `/diagnose` against that stack: `/api/health-check` → `reachable: true` (backend `UP`),
  `GET /api/v1/models` → 401 JSON, `POST /api/v1/auth/login` → 401 JSON,
  `POST /api/v1/tools/document_create` → 401 JSON.
- Merged surface against a live stack (proxy + fake provider): `POST /api/v1/ask/stream` → `sources` +
  `spring.io` + `done`, `POST /api/v1/models/refresh` → 200 with `available: true`,
  `GET /api/v1/discover?topic=india` → 1 item with a thumbnail, and the session appears in the sidebar list.
- **CORS regression through the proxy**: `POST /api/v1/auth/register` with
  `Origin: https://3000-cs-….cloudshell.dev` returned **201 with `Set-Cookie`**; before the fix the same call
  returned `403 Invalid CORS request`. Wrong password → 401 JSON, unauthenticated tool call → 401 JSON.

## 3. Frontend suites

| File | What it covers |
|---|---|
| `lib/citations.test.ts` | answer segmentation into text/citation runs, unknown markers preserved, anchor rewriting |
| `lib/utils.test.ts` | host extraction, truncation, pluralization |
| `components/chat/composer.test.tsx` | send disabled when empty, Enter submits, Shift+Enter inserts a newline, stop replaces send while streaming |
| `components/chat/message-item.test.tsx` | Markdown + code block with copy control, streaming placeholder, user edit action, failed state |
| `app/(auth)/login/login-form.test.tsx` | Zod validation blocks an invalid email and a missing password before any API call |
| `components/artifacts/artifact-viewer.test.tsx` | PDF frames, DOCX preview URL, zoom in/out/reset, native images, empty state |
| `components/search/search-verticals.test.tsx` | switching to the Images vertical renders thumbnails from the tool API |
| `lib/api/client.test.ts` | transport failure → `NETWORK_ERROR` with guidance, API error envelope preserved, data unwrapped |
| `lib/api/http-failure.test.ts` | `Invalid CORS request` named explicitly, non-JSON 403 explained as a proxy rejection, 413 body-too-large, generic statuses |
| `components/ask/ask-home.test.tsx` | unified hero, default SEARCH mode, Chat toggle, suggestion runs immediately |

Result: **36 tests, 0 failures** (`vitest run`).

### CLI

`cli/test/sse.test.mjs` covers frames split across chunks, raw (non-JSON) payloads, default event names and
the trailing flush; `cli/test/render.test.mjs` covers terminal Markdown and source formatting.
Result: **7 tests, 0 failures** (`node --test`).

`test/render.tsx` wraps components in the same providers the app uses (Radix tooltip provider), so tests
exercise the real component tree.

## 4. What is not automated

- Live provider calls (need real keys and spend money).
- Browser end-to-end flows (no Playwright suite shipped).
- Docker image builds (no Docker daemon in the build environment).
- Load/performance testing of SSE fan-out.
