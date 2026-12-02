# Tool catalogue

Every tool is a separate Java file implementing `com.ratvic.tools.Tool`:

```
tools/
├── Tool.java                 contract: name, description, category, inputSchema, execute
├── ToolRegistry.java         name → tool lookup, catalog for the UI/CLI
├── ToolRunner.java           validation, execution, audit row, error mapping
├── AbstractSearchTool.java   shared search execution + result cache
├── WebSearchTool.java        web_search
├── ImageSearchTool.java      image_search
├── VideoSearchTool.java      video_search
├── NewsSearchTool.java       news_search
├── WebPageFetchTool.java     web_page
├── PdfExtractTool.java       pdf_read
└── DocumentRenderTool.java   document_create
```

Call them over HTTP:

```bash
GET  /api/v1/tools                 # catalogue with JSON Schemas
POST /api/v1/tools/{name}          # body = arguments
```

The response is always a `ToolResultDto`:

```json
{ "tool": "image_search", "success": true, "summary": "8 images from Serper",
  "data": [ ... ], "error": null, "latencyMs": 412 }
```

A tool that runs but rejects its arguments (e.g. an unsupported document format) returns HTTP 200 with
`success: false` and a readable `error`; an unknown tool name is HTTP 400. Provider failures never leak
keys or stack traces.

---

## `web_search`

Search the web through the configured provider. Used by AI Search and by grounded chat.

```json
{ "query": "spring boot 3.4 changes", "maxResults": 6 }
```

Returns `SearchHit[]`: `index`, `title`, `url`, `domain`, `snippet`, `publishedAt`, `thumbnailUrl`,
`mediaUrl`. Cached for `CACHE_SEARCH_TTL` (default 600 s) per provider + vertical + query.

## `image_search`

```json
{ "query": "rust programming logo", "maxResults": 8 }
```

`thumbnailUrl` for the grid, `mediaUrl` for the full-size viewer. Serper and Brave support this vertical;
Tavily returns image URLs with `include_images`.

## `video_search`

```json
{ "query": "how sse works", "maxResults": 6 }
```

Requires a provider with a video vertical (Brave or Serper). Tavily refuses with a clear message instead of
returning an empty list.

## `news_search`

```json
{ "query": "rbi repo rate", "maxResults": 8 }
```

Returns headlines with `publishedAt` when the provider supplies a date.

## `web_page`

```json
{ "url": "https://spring.io/blog/2024/11/21/spring-boot-3-4-0-available-now" }
```

Extracts `title`, `description`, `image`, `siteName`, `faviconUrl`, `text` (8 000 chars max, `truncated`
flag). Public http(s) only: loopback, private, link-local and unresolvable hosts are refused by
`common/net/UrlGuard` (SSRF guard), and the fetch is capped at 2 MB.

## `pdf_read`

```json
{ "url": "https://example.com/report.pdf" }
{ "artifactId": "9f2f…" }
```

Returns `pages`, `characters`, `truncated`, `text` (20 000 chars max). Artifact ids must belong to the
caller.

## `document_create`

```json
{
  "format": "pdf",
  "title": "Ratvic quarterly review",
  "subtitle": "Q3",
  "sections": [
    { "heading": "Highlights", "paragraphs": ["Streaming latency dropped."], "bullets": ["Redis cache", "Tool-per-file"] }
  ]
}
```

`format` is `pdf`, `docx`, `pptx` or `html`. Returns `artifactId`, `kind`, `fileName`, `mimeType`,
`sizeBytes`, `contentUrl` (signed, expiring) and the section count. The artifact is stored and appears in
`GET /api/v1/artifacts`.

---

## Adding a tool

1. Create `tools/MyTool.java` implementing `Tool` (name, description, category, JSON Schema, execute).
2. Annotate it `@Component` so `ToolRegistry` picks it up — no registry edits.
3. Inject what you need (services, cache, providers); return `ToolResult.ok(...)` or throw an `ApiException`
   for a client error.
4. Add a unit test with a fake HTTP server if it talks to the network.
5. The tool shows up automatically in `GET /api/v1/tools`, in Settings and in `ratvic tools`.
