# API reference

Base URL: `/api/v1` · JSON everywhere · UUID identifiers · ISO-8601 UTC timestamps ·
OpenAPI at `/v3/api-docs`, Swagger UI at `/swagger-ui.html`.

## 1. Envelope

Success:

```json
{ "success": true, "data": { }, "meta": { "page": 0, "size": 20, "total": 3, "totalPages": 1 } }
```

Failure:

```json
{ "success": false, "error": { "code": "PROVIDER_NOT_CONFIGURED", "message": "..." } }
```

`meta` is present only on paginated lists.

## 2. Authentication

| Method | Path | Body | Notes |
|---|---|---|---|
| POST | `/auth/register` | `email`, `password`, `displayName?` | 201, sets refresh cookie |
| POST | `/auth/login` | `email`, `password` | 200, sets refresh cookie |
| POST | `/auth/refresh` | — (cookie) | 200, rotates the refresh token |
| POST | `/auth/logout` | — (cookie) | revokes the token, clears the cookie |
| GET | `/auth/me` | — | current user |

`Authorization: Bearer <accessToken>` on every other endpoint. Passwords need ≥ 10 characters with a
letter and a digit. The refresh cookie is `HttpOnly`, `SameSite=Lax`, path `/api/v1/auth`.

## 3. Users, models, usage

| Method | Path | Purpose |
|---|---|---|
| GET | `/users/me` | profile |
| PATCH | `/users/me` | `displayName`, `defaultModelKey`, `theme` (`light`/`dark`/`system`) |
| GET | `/users/me/preferences` | theme + default model |
| PUT | `/users/me/preferences` | update preferences |
| GET | `/models` | all enabled models with an `available` flag |
| GET | `/models/available` | models whose provider has credentials |
| GET | `/models/providers` | provider keys with `configured` booleans |
| GET | `/usage/summary` | message count, input/output tokens, conversation counts |
| GET | `/admin/provider-health` | ADMIN only; provider and search configuration status |

## 3b. Unified ask (search + chat)

| Method | Path | Purpose |
|---|---|---|
| POST | `/ask/stream` | one streaming turn for the merged surface |

```json
{ "content": "what changed in spring boot 3.4?", "mode": "SEARCH", "modelKey": "auto", "incognito": false,
  "conversationId": "optional-existing-id" }
```

- `mode: SEARCH` runs the web search tool, streams `sources` before the first token, and stores `[n]`
  citations. `mode: CHAT` answers from the model alone.
- Without `conversationId` a new conversation is created and its id arrives in `message_start`.
- `incognito: true` persists **nothing** (no conversation, message, citation or search session) but still
  returns sources and citations in the stream.
- Events: `message_start` (`conversationId`, `messageId`, `model`, `provider`, `grounded`, `incognito`) →
  `sources` → `delta`… → `done` (`citations`) → EOF.

## 3c. Discover

| Method | Path | Purpose |
|---|---|---|
| GET | `/discover?topic=top\|technology\|ai\|business\|science\|sports\|india\|world&limit=12` | live headlines |
| GET | `/discover/topics` | available topics |

Items carry `title`, `url`, `domain`, `snippet`, `publishedAt`, `thumbnailUrl`, `mediaUrl`. The feed is cached
for 10 minutes per topic and reports `cached: true` on a hit. Without a search provider it returns
`PROVIDER_NOT_CONFIGURED`.

## 3d. Model catalog refresh

`POST /models/refresh` evicts the cached catalog (keys embed a fingerprint of configured providers) and
returns the fresh list — use it after adding an API key instead of waiting for the TTL.

## 4. AI Chat

| Method | Path | Purpose |
|---|---|---|
| POST | `/chat/conversations` | create (`title?`, `modelKey?`) |
| GET | `/chat/conversations` | list `AI_CHAT` only (`q`, `page`, `size`) |
| GET | `/chat/conversations/{id}` | conversation + messages + stored `citations` |
| PATCH | `/chat/conversations/{id}` | rename |
| DELETE | `/chat/conversations/{id}` | delete with cascade |
| POST | `/chat/conversations/{id}/messages` | non-streaming turn; returns both messages |
| POST | `/chat/conversations/{id}/stream` | SSE turn (`content`, `modelKey`) |
| PATCH | `/chat/messages/{id}` | edit a user message (`content`) |
| POST | `/chat/messages/{id}/continue` | SSE reply to an edited user message |
| POST | `/chat/messages/{id}/regenerate` | SSE replacement for an assistant message |

`modelKey` accepts a model key from `/models` or `"auto"` (or omit it) for automatic routing.
`webSearch: true` grounds the turn in fresh web results: the API runs `web_search`, stores the sources,
streams a `sources` event before the first token, and persists `[n]` citations against the assistant
message.

### Chat SSE events

| Event | Data |
|---|---|
| `message_start` | `conversationId`, `messageId`, `model`, `provider`, `grounded`, `replacedMessageId?` |
| `sources` | `sources[]` — only when the turn is grounded (`"webSearch": true`) |
| `delta` | `text` |
| `done` | `conversationId`, `messageId`, `model`, `finishReason`, `inputTokens`, `outputTokens`, `citations` |
| `error` | `code`, `message` |

## 5. AI Search

| Method | Path | Purpose |
|---|---|---|
| POST | `/search` | run a search, return the finished answer |
| POST | `/search/stream` | SSE search (`query`, `modelKey?`, `maxResults?` 1–10) |
| GET | `/search/history` | `AI_SEARCH` conversations (`q`, `page`, `size`) |
| GET | `/search/history/{id}` | session detail: query, sources, messages, citations |
| DELETE | `/search/history/{id}` | delete the session and its conversation |
| GET | `/search/history/{id}/sources` | stored sources for a session |

`{id}` is the conversation id, which is what the history list returns.

`POST /search` returns:

```json
{
  "conversationId": "uuid",
  "sessionId": "uuid",
  "messageId": "uuid",
  "query": "spring boot 3.4 changes",
  "answer": "Spring Boot 3.4 adds virtual threads [1] ...",
  "modelKey": "gpt-4o-mini",
  "provider": "serper",
  "sources": [{ "index": 1, "title": "...", "url": "...", "domain": "spring.io", "snippet": "...", "faviconUrl": "...", "publishedAt": null }],
  "citations": [{ "marker": 1, "sourceIndex": 1, "title": "...", "url": "...", "domain": "spring.io" }],
  "relatedQuestions": ["..."],
  "createdAt": "2026-01-01T00:00:00Z"
}
```

### Search SSE events

| Event | Data |
|---|---|
| `search_start` | `conversationId`, `sessionId`, `messageId`, `query`, `model`, `provider`, `sources`, `relatedQuestions` |
| `delta` | `text` |
| `done` | `conversationId`, `sessionId`, `messageId`, `citations`, `finishReason`, `inputTokens`, `outputTokens` |
| `error` | `code`, `message` |

Sources and related questions arrive before the first token, so the UI can render cards while the answer
streams.

## 5b. Tools

| Method | Path | Purpose |
|---|---|---|
| GET | `/tools` | catalogue: name, display name, description, category, JSON Schema |
| POST | `/tools/{name}` | execute a tool with a JSON body of arguments |

Response is a `ToolResultDto` (`tool`, `success`, `summary`, `data`, `error`, `latencyMs`). A tool that
rejects its arguments returns HTTP 200 with `success: false`; an unknown tool name is HTTP 400. Inputs and
outputs per tool: [TOOLS.md](TOOLS.md).

## 5c. Artifacts and export

| Method | Path | Purpose |
|---|---|---|
| POST | `/chat/conversations/{id}/export?format=pdf\|docx\|pptx\|html` | render the latest answer into a stored artifact |
| GET | `/artifacts?conversationId=` | list artifacts (all of the caller's when the filter is omitted) |
| GET | `/artifacts/{id}` | metadata, including `contentUrl` and `previewUrl` |
| GET | `/artifacts/{id}/link` | fresh signed content URL |
| GET | `/artifacts/{id}/content?token=…[&variant=preview]` | bytes; **no Authorization header required** |

The content endpoint is authorised by an HMAC token bound to `(artifactId, userId, expiry)` because
`<img>`, `<iframe>` and `<video>` cannot send headers. Tokens are URL-safe base64 and expire after
`ARTIFACT_LINK_TTL` (default 2 h). HTML is served with `Content-Security-Policy: sandbox …`.

```json
{
  "id": "…", "kind": "PDF", "title": "Ratvic report", "fileName": "ratvic-report.pdf",
  "mimeType": "application/pdf", "sizeBytes": 920, "conversationId": "…", "messageId": "…",
  "inlineViewable": true, "hasPreview": true,
  "contentUrl": "/api/v1/artifacts/…/content?token=…",
  "previewUrl": "/api/v1/artifacts/…/content?token=…&variant=preview",
  "createdAt": "2026-01-01T00:00:00Z"
}
```

## 6. Conversations (both products)

| Method | Path | Purpose |
|---|---|---|
| GET | `/conversations?type=AI_CHAT` | chat history |
| GET | `/conversations?type=AI_SEARCH` | search history |
| GET | `/conversations/{id}` | detail (type-agnostic read) |
| PATCH | `/conversations/{id}` | rename |
| DELETE | `/conversations/{id}` | delete |

## 7. Error codes

| Code | HTTP | Meaning |
|---|---|---|
| `VALIDATION_FAILED` | 400 | bean validation failed; `details.fields` maps field → message |
| `BAD_REQUEST` | 400 | unparsable or semantically invalid request (includes type mismatch) |
| `UNAUTHORIZED` | 401 | missing/expired token or invalid credentials |
| `FORBIDDEN` | 403 | authenticated but not allowed |
| `NOT_FOUND` | 404 | missing, or not owned by the caller |
| `CONFLICT` | 409 | e.g. email already registered |
| `PAYLOAD_TOO_LARGE` | 413 | upload exceeded the configured limit |
| `RATE_LIMITED` | 429 | rate limit hit; `Retry-After: 60` |
| `PROVIDER_ERROR` | 502 | upstream AI/search provider failed |
| `PROVIDER_NOT_CONFIGURED` | 503 | no credentials for the required provider |
| `INTERNAL_ERROR` | 500 | unexpected failure; details stay in server logs |

## 8. Example session

```bash
API=http://localhost:8080/api/v1

TOKEN=$(curl -s -X POST $API/auth/register -H 'Content-Type: application/json' \
  -d '{"email":"me@example.com","password":"Password12345","displayName":"Me"}' \
  | python3 -c 'import json,sys;print(json.load(sys.stdin)["data"]["accessToken"])')

CONV=$(curl -s -X POST $API/chat/conversations -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"title":"New chat"}' \
  | python3 -c 'import json,sys;print(json.load(sys.stdin)["data"]["id"])')

curl -N -X POST $API/chat/conversations/$CONV/stream -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"content":"Explain SSE in one paragraph","modelKey":"auto"}'
```
