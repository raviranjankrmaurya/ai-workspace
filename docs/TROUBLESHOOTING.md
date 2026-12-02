# Troubleshooting

## The API starts but every answer fails with `PROVIDER_NOT_CONFIGURED`

No provider credentials are visible to the backend. Check the exact variable name in the error message
(`OPENAI_API_KEY`, `ANTHROPIC_API_KEY`, `GOOGLE_AI_API_KEY`, `DEEPSEEK_API_KEY`, `XAI_API_KEY`,
`MISTRAL_API_KEY`, `GROQ_API_KEY`), set it, and restart. Confirm with:

```bash
curl -s localhost:8080/api/v1/models/providers -H "Authorization: Bearer $TOKEN"
```

This is deliberate: the platform never returns a fake answer.

## "I added an API key but the models still show as unavailable"

Two things have to line up:

1. **The variable name must match.** `OPENAI_API_KEY`, `ANTHROPIC_API_KEY`, `GOOGLE_AI_API_KEY`,
   `DEEPSEEK_API_KEY`, `XAI_API_KEY`, `MISTRAL_API_KEY`, `GROQ_API_KEY`. `GEMINI_API_KEY` or `OPEN_AI_KEY`
   are silently ignored — `GET /api/v1/models/providers` shows `configured: false` for that provider.
2. **The catalog cache must be refreshed.** Catalog responses are cached (in Redis when
   `CACHE_REDIS_ENABLED=true`, so the entry survives restarts). The cache key includes a fingerprint of which
   providers are configured, so a restart with a new key produces a fresh entry automatically. To force it:

   ```bash
   curl -X POST localhost:8080/api/v1/models/refresh -H "Authorization: Bearer $TOKEN"
   ```

   or use **Refresh model catalog** in the model menu (it also re-reads the provider status).

Check the running container actually has the value:

```bash
docker compose exec backend printenv | grep -E "OPENAI|ANTHROPIC|GOOGLE|DEEPSEEK|XAI|MISTRAL|GROQ"
```

If it is missing there, `.env` was not picked up — `docker compose up -d backend` (env changes need a
recreate, not just a restart).

## AI Search says no search provider is configured

Set one of `TAVILY_API_KEY`, `BRAVE_SEARCH_API_KEY`, `SERPER_API_KEY`. If `SEARCH_PROVIDER` names a
provider you have no key for, the registry falls back to any configured provider — but it cannot invent
one.

## `ProviderException` / 502 from a provider

The upstream API rejected the call. Common causes:

| Symptom | Cause |
|---|---|
| `401` in the message | wrong or revoked key |
| `429` | provider quota exhausted |
| `400 ... model` | model id in `model_configurations` no longer exists upstream |
| timeout | provider slow; raise `OPENAI_TIMEOUT` / `ANTHROPIC_TIMEOUT` etc. (ISO-8601 duration, e.g. `PT120S`) |

Provider error bodies are truncated to 300 characters and never include your key.

## `JWT_SECRET (app.security.jwt-secret) must be at least 32 bytes long`

Generate one: `openssl rand -base64 48`. The check runs at startup so a weak secret cannot reach
production silently.

## `403 Invalid CORS request` on login or register

Symptom: the page loads, GET calls work, but every POST returns `403` with the body `Invalid CORS request`
(plain text, not Ratvic's JSON). DevTools shows it on `/api/v1/auth/register` or `/api/v1/auth/login`.

**Cause.** Browsers attach an `Origin` header to *every* POST, even same-origin ones. The frontend proxies
`/api` to the backend, and if that proxy forwards the browser's `Origin`, Spring Security's CORS processor
compares it with `CORS_ALLOWED_ORIGINS` (default `http://localhost:3000`). A port preview such as
`https://3000-cs-….cloudshell.dev` is not in that list, so the request is refused before it reaches a
controller.

**Fix.** The proxy is the API's client, so it drops the browser's provenance headers (`origin`, `referer`,
`sec-fetch-*`) before calling the backend — see `frontend/app/api/[...path]/route.ts`. Rebuild the frontend
image after pulling a version that includes this. GETs never showed the problem because they carry no
`Origin`.

**If you call the API directly** (browser → backend, no proxy), add the real origin instead:

```bash
CORS_ALLOWED_ORIGINS=https://your-frontend-host
```

Confirm with `/diagnose`: every row should read `401 · application/json`. If a row says
`Invalid CORS request`, the Origin is still reaching the API.

## Render deploy: "Exited with status 1" right after startup

Log me ye line dhundein:

```
java.lang.IllegalStateException: app.security.jwt-secret (JWT_SECRET) must be at least 32 bytes long.
```

Matlab `JWT_SECRET` set nahi hai, khaali hai, ya 32 bytes se chhota hai. App jaan-boojh kar fail hoti hai —
kamzor secret se tokens sign karna unsafe hai.

```bash
./scripts/generate-secrets.sh      # JWT_SECRET aur APP_ENCRYPTION_KEY print karta hai
```

Render → service → **Environment** me dono add karein (value me newline na aaye), save karein — service
restart hoke up ho jayegi. `APP_ENCRYPTION_KEY` ke bina keys `JWT_SECRET` se derive hoti hain, is liye use bhi
set karein aur baad me badlein nahi (warna users ki stored provider keys decrypt nahi hongi).

Deploy log me `No open ports detected, continuing to scan...` dikhna normal hai jab app start hote waqt crash
ho jaye — port bind hi nahi hota. Pehle asli exception padhein, usi ke baad port ki baat karein.

## Deploy fails with "Could not create the artifact storage directory" / AccessDeniedException

```
Factory method 'storageService' threw exception ... /data/artifacts
Caused by: java.nio.file.AccessDeniedException: /data
```

`ARTIFACT_STORAGE_DIR` aisi jagah point kar raha hai jahan container user (uid 10001) likh nahi sakta — aam
taur par `/data`, kyunki Render par `/data` sirf **disk attach** karne par milta hai.

- Disk nahi hai (free plan): variable hata dein. Default `/app/data/artifacts` hai, jo image me writable hai.
  Files restart par mit jayengi — ye artifact feature ka expected behaviour hai.
- Disk hai: Render → service → **Disks** me mount path `/data` rakhein, phir `ARTIFACT_STORAGE_DIR=/data/artifacts`.

Naye build me app is halat me crash nahi hoti: warning log karke `/tmp/ratvic-artifacts` par chalti hai. Asli
path `GET /api/v1/admin/provider-health` ke `storage` field me milta hai.

## Provider returns 404 "model is no longer available"

Providers retire model ids (Gemini did it with `gemini-2.5-flash`). The catalog key is stable; the id sent to
the provider lives in `model_configurations.upstream_model_key`, so you can retarget it without a redeploy:

```bash
# as an ADMIN user
curl -X PATCH https://<api>/api/v1/admin/models/gemini-2.5-flash \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"upstreamModelKey":"gemini-3.5-flash-lite","displayName":"Gemini 3.5 Flash Lite"}'
```

`GET /api/v1/admin/models` lists every catalog entry with its current upstream id. Migration V7 already points
the seeded Gemini models at current ids and disables the retired ones; a user can always bypass the catalog by
adding their own OpenAI-compatible endpoint in Settings.

## Verification code nahi aa raha / "That code is not valid"

1. **Address deliverable hona chahiye.** `abc@123.com` jaisa domain mail accept nahi karta — Gmail/Outlook jaisa
   real inbox use karein.
2. **`RESEND_API_KEY` + verified `EMAIL_FROM`.** `onboarding@resend.dev` sirf Resend account owner ko bhejta hai;
   baaki sab ke liye apna domain verify karein.
3. **Purana account.** OTP column V5 migration se aaya hai; us se pehle bane account ke paas code nahi hoga.
   Banner me **Resend email** dabaein — naya code ban jayega.
4. **Code 24 ghante me expire** hota hai aur email address se bandha hota hai (doosre account par kaam nahi karega).
5. Register response me `verification.sent` dekhein: `false` matlab mail nikla hi nahi (transport ya address ki
   dikkat), `true` matlab nikla — spam folder bhi dekh lein.

## A 403 whose body is not Ratvic's JSON and is not CORS

Some port previews and corporate gateways reject write requests outright. `/diagnose` tells you which row
fails; if the POST rows fail with an HTML or empty body while `GET /api/v1/models` returns JSON, the edge is
blocking writes. Use a tunnel instead of the preview:

```bash
gcloud cloud-shell ssh --ssh-flag="-L 3000:localhost:3000"
# then open http://localhost:3000
```

## "An unexpected error occurred" / "Cannot reach the Ratvic API" on login or register

The browser could not reach the API. Since the UI calls `/api` on its own origin, this means the frontend's
proxy could not reach the backend:

```bash
docker compose ps                 # is ratvic-backend-1 running/healthy?
docker compose logs --tail=50 backend
curl -s http://localhost:8080/actuator/health
```

- Inside Compose the proxy target is `http://backend:8080`. If you moved the backend to another host or port,
  set `BACKEND_INTERNAL_URL` on the frontend service and restart it.
- Behind a forwarded URL (Cloud Shell, Codespaces, ngrok) open **port 3000 only**; do not point the browser at
  `http://localhost:8080`, which does not exist from the browser's point of view and is blocked as mixed
  content on an HTTPS page.
- If you deliberately set `NEXT_PUBLIC_API_BASE_URL`, it is compiled into the bundle: rebuild the frontend
  after changing it.

## Login works but the session disappears on refresh

The refresh cookie is `HttpOnly` on the same origin. Over HTTPS set `REFRESH_COOKIE_SECURE=true`; over plain
HTTP leave it `false`, otherwise the browser silently drops the cookie. The proxy forwards `Set-Cookie`
verbatim, so a cookie that is missing almost always means this flag does not match the scheme.

## 401 immediately after signing in

- The frontend calls the API cross-origin; the refresh cookie requires `credentials: "include"` (the
  client already sets it) and a `CORS_ALLOWED_ORIGINS` value that matches the browser origin exactly.
- Behind HTTPS set `REFRESH_COOKIE_SECURE=true`, otherwise the cookie is dropped.
- An access token lives 15 minutes; the client refreshes automatically once per 401. Persistent 401s mean
  the refresh token was revoked (logout elsewhere) — sign in again.

## 403 on `/api/v1/admin/provider-health`

That endpoint requires `ROLE_ADMIN`. New registrations are `USER`; promote deliberately:

```sql
update users set role = 'ADMIN' where email = 'you@example.com';
```

## Flyway fails on startup

- `Schema "public" is up to date` is normal.
- A failed migration leaves a row in `flyway_schema_history` with `success = false`; fix the cause, then
  remove that row (dev only) or restore from backup.
- Never edit an applied migration in a shared database; add a new version.

## Chat streams but the answer is empty

Look for `error` events in the stream and check the assistant message row:

```sql
select id, status, error_message, length(content) from messages order by created_at desc limit 5;
```

`status = FAILED` with a partial `content` means the provider dropped mid-stream; the partial text is
kept so nothing is lost.

## Rate limited (429) during testing

Raise the limits for local work: `RATE_LIMIT_AUTH=1000`, `RATE_LIMIT_CHAT=1000`,
`RATE_LIMIT_SEARCH=1000`, or `RATE_LIMIT_ENABLED=false`.

## `/actuator/health` reports DOWN because of Redis

Redis is optional. Leave `REDIS_HEALTH_ENABLED=false` (the default) unless Redis is part of your
deployment, or point `REDIS_HOST`/`REDIS_PORT` at a running instance.

## Frontend builds but every API call fails in the browser

`NEXT_PUBLIC_API_BASE_URL` is compiled into the bundle. In Docker it is a build arg, so rebuild after
changing it:

```bash
docker compose build --no-cache frontend
```

## Markdown or code blocks look unstyled

Tailwind scans `app/`, `components/` and `lib/`. If you add a new top-level folder with class names, add
it to `content` in `tailwind.config.ts`.

## Artifact links return 404 or expire

Content URLs carry an HMAC token that expires after `ARTIFACT_LINK_TTL` (default 2 h). Ask for a fresh one
with `GET /api/v1/artifacts/{id}/link`, or reload the chat (the UI re-signs on every fetch). A token only
works for the artifact and user it was signed for; changing either invalidates it.

## `web_page` / `pdf_read` refuse a URL

Both tools block loopback, private, link-local and unresolvable hosts, and only accept http/https. That is
deliberate (SSRF protection) — internal URLs cannot be fetched. If you need an internal source, ingest it
through a proper connector instead of relaxing the guard.

## Search vertical returns "does not support" 

Tavily has no video vertical. Use Brave or Serper for `video_search`, or switch `SEARCH_PROVIDER`.

## Documents fail to generate

- Check the backend user can write `ARTIFACT_STORAGE_DIR`.
- A conversation export needs at least one assistant answer: `400 BAD_REQUEST` means there is nothing to
  export yet.
- `413`/`BadRequest` on size means the artifact exceeded `ARTIFACT_MAX_BYTES` (25 MB default).

## Cache seems stale after changing the model catalog

Model and provider responses are cached for `CACHE_MODEL_TTL` (300 s). Either wait, restart, or bump the key
version in `ModelCatalogService` when you change the shape of the payload.

## Redis is configured but nothing is shared

Set both `CACHE_REDIS_ENABLED=true` and `RATE_LIMIT_REDIS_ENABLED=true`; `GET /api/v1/admin/provider-health`
reports `cache.shared` so you can confirm it from the API.

## Tests fail with `Could not self-attach to current VM` (Mockito)

Some sandboxes forbid JVM agent self-attachment. The repository already sets the subclass mock maker
(`backend/src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker`), so this should not
appear; if a new test needs a final class mocked, use a fake implementation instead.

## `failed to extract layer … no space left on device` during `docker compose build`

The image export ran out of disk, not memory. The frontend image ships Next's traced standalone server
(~80 MB of runtime files) rather than a full `node_modules` tree, so this usually means old images and build
cache are still occupying the Docker volume.

```bash
./scripts/free-disk.sh      # build cache + unused images + stopped containers (keeps named volumes)
docker compose build
```

That script never touches named volumes, so your Postgres data survives. If you are still tight and accept
losing local data:

```bash
docker compose down -v      # removes postgres/redis/artifact volumes
```

Check the space you actually have:

```bash
df -h /var/lib/docker / 2>/dev/null || df -h /
docker system df
```

Cloud Shell gives Docker a small quota; two full rebuilds of the old (node_modules-based) frontend image were
enough to fill it. With the standalone image a rebuild needs roughly a third of the previous space.

## `docker compose up` waits forever on the backend

The backend healthcheck has a 40-second `start_period` because Flyway and Hibernate warm-up can be slow
on small machines. Check `docker compose logs backend`; a JWT secret error appears immediately.

## Everything looks fine but responses stop mid-answer

`spring.mvc.async.request-timeout` is 300 s and SSE emitters use the same ceiling. Very long answers on
slow providers can hit it; raise `SSE_TIMEOUT_MS` in `ChatService`/`SearchService` together with the MVC
timeout.
