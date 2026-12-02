# Setup guide

## 1. Prerequisites

| Tool | Version | Needed for |
|---|---|---|
| Java (JDK) | 21+ | backend |
| Maven | 3.9+ (or the bundled `mvnw`) | backend |
| Node.js | 20+ | frontend |
| PostgreSQL | 14+ (16 recommended) | persistence |
| Redis | 7+ | optional, shared rate limiting |
| Docker + Compose | any recent | the containerised path |

## 2. Configuration

```bash
cp .env.example .env
```

Set at minimum:

```bash
JWT_SECRET=$(openssl rand -base64 48)
DATABASE_URL=jdbc:postgresql://localhost:5432/ratvic
DATABASE_USER=ratvic
DATABASE_PASSWORD=ratvic
```

Then at least one AI provider key, and one search key if you want AI Search:

```bash
OPENAI_API_KEY=sk-...
TAVILY_API_KEY=tvly-...
```

`JWT_SECRET` shorter than 32 bytes fails fast at startup with a clear message — that is intentional.

## 3. Run with Docker Compose

```bash
docker compose up --build
```

Order: PostgreSQL and Redis become healthy → backend applies Flyway migrations and starts → frontend
starts.

Image sizes: backend ~230 MB (JRE + jar), frontend ~150 MB (Next standalone output). If a build fails with
`no space left on device`, run `./scripts/free-disk.sh` and build again — it clears build cache and unused
images but keeps your data volumes.

| Service | URL |
|---|---|
| Frontend | http://localhost:3000 |
| API | http://localhost:8080 |
| Health | http://localhost:8080/actuator/health |
| Swagger UI | http://localhost:8080/swagger-ui.html |

Notes:

- **The frontend proxies `/api` to the backend** (`app/api/[...path]/route.ts` → `BACKEND_INTERNAL_URL`,
  default `http://backend:8080`). The browser therefore calls the same origin it was served from, which is
  why no CORS, mixed-content or forwarded-port configuration is needed.
- `NEXT_PUBLIC_API_BASE_URL` stays **empty** by default. Set it only if the browser must call a different
  origin directly; CORS must then allow that origin.
- Compose passes the same `.env` to the backend via `env_file`, and overrides the database host to the
  `postgres` service.

### 3.1 Running behind a forwarded URL (Cloud Shell, Codespaces, tunnels)

Open the forwarded **port 3000** only. The page talks to `/api` on its own host, and the Next server reaches
the backend over the compose network, so the preview's HTTPS origin is never mixed with an HTTP API call.

If you expose the backend separately and want the browser to hit it directly:

```bash
NEXT_PUBLIC_API_BASE_URL=https://<your-backend-host>
CORS_ALLOWED_ORIGINS=https://<your-frontend-host>
```

then rebuild the frontend (`docker compose build frontend`) because that value is compiled into the bundle.

If write requests fail with a non-JSON 403, the preview proxy is rejecting them. Open `/diagnose` to confirm,
then tunnel the port instead of using the preview:

```bash
gcloud cloud-shell ssh --ssh-flag="-L 3000:localhost:3000"
# open http://localhost:3000
```

## 4. Run locally without Docker

### 4.1 PostgreSQL

```bash
docker run -d --name aw-postgres -p 5432:5432 \
  -e POSTGRES_DB=ratvic -e POSTGRES_USER=ratvic -e POSTGRES_PASSWORD=ratvic \
  postgres:16-alpine
```

### 4.2 Backend

```bash
cd backend
export DATABASE_URL=jdbc:postgresql://localhost:5432/ratvic
export DATABASE_USER=ratvic
export DATABASE_PASSWORD=ratvic
export JWT_SECRET="$(openssl rand -base64 48)"
export OPENAI_API_KEY=sk-...      # optional
export TAVILY_API_KEY=tvly-...    # optional
mvn spring-boot:run
```

Flyway applies `V1__init.sql` and `V2__seed_model_catalog.sql` on first start.

### 4.3 Frontend

```bash
cd frontend
npm install
NEXT_PUBLIC_API_BASE_URL=http://localhost:8080 npm run dev
```

Open http://localhost:3000, create an account, and start a chat.

## 5. Adding a provider key

Provider keys are read from environment variables into typed configuration
(`app.providers.<provider>`), and each adapter reports `isConfigured()` from that value.

1. Set the variable, e.g. `ANTHROPIC_API_KEY=sk-ant-...`.
2. Restart the backend.
3. `GET /api/v1/models/providers` should now report `"configured": true` for `anthropic`.
4. The models of that provider become selectable in the UI (`available: true`).

To point a provider at a gateway, override its base URL: `OPENAI_BASE_URL`, `ANTHROPIC_BASE_URL`,
`GOOGLE_AI_BASE_URL`, `DEEPSEEK_BASE_URL`, `XAI_BASE_URL`, `MISTRAL_BASE_URL`, `GROQ_BASE_URL`.

## 6. Adding a model

Models are data. Insert a row (new Flyway migration for shared environments):

```sql
insert into model_configurations
  (id, provider_id, model_key, display_name, context_window, max_output_tokens,
   input_cost_per_million, output_cost_per_million, capabilities, tier,
   supports_streaming, supports_tools, is_default, enabled)
values
  (gen_random_uuid(), (select id from model_providers where provider_key = 'openai'),
   'gpt-4.1-mini', 'GPT-4.1 mini', 1000000, 32768, 0.40, 1.60, 'chat,code,long-context',
   'FAST', true, true, false, true);
```

`tier` drives automatic routing: `FAST`, `BALANCED`, `POWERFUL`.

## 7. Switching the search provider

```bash
SEARCH_PROVIDER=brave
BRAVE_SEARCH_API_KEY=...
```

If the named provider is not configured, the registry falls back to any configured provider; if none is
configured, the API returns `PROVIDER_NOT_CONFIGURED` with the exact variable names to set.

## 8. Enabling Redis-backed rate limiting

```bash
REDIS_HOST=localhost
RATE_LIMIT_REDIS_ENABLED=true
REDIS_HEALTH_ENABLED=true   # include Redis in /actuator/health
```

Without Redis the limiter is a per-instance fixed window, which is correct for a single backend.

## 8b. Cache, artifacts and the CLI

```bash
# Share the cache across replicas (needs Redis)
CACHE_REDIS_ENABLED=true
CACHE_MODEL_TTL=300
CACHE_SEARCH_TTL=600

# Where generated documents live
ARTIFACT_STORAGE_DIR=./data/artifacts
ARTIFACT_LINK_TTL=PT2H
```

The storage directory must be writable by the backend user; in Compose it is the `artifact-data` volume.
Artifact links are served through the same `/api` proxy, so PDFs and videos open in the viewer without extra
host configuration.

Terminal client:

```bash
cd cli
npm install -g .                    # or: node ./bin/ratvic.mjs
ratvic --base-url http://localhost:8080 login
ratvic ask "what changed in spring boot 3.4"
ratvic chat --web                   # streaming chat, /file pdf to export
ratvic tools
```

Sessions are stored in `~/.ratvic/config.json` with mode 0600.

## 9. Database migrations

```bash
cd backend
mvn flyway:info -Dflyway.url=$DATABASE_URL -Dflyway.user=$DATABASE_USER -Dflyway.password=$DATABASE_PASSWORD
```

Migrations are additive and versioned; never edit an applied migration in a shared environment.

## 10. Production checklist

- [ ] Strong `JWT_SECRET` from a secret manager, rotated on a schedule.
- [ ] `REFRESH_COOKIE_SECURE=true` behind HTTPS.
- [ ] `CORS_ALLOWED_ORIGINS` restricted to your real frontend origin.
- [ ] `RATE_LIMIT_REDIS_ENABLED=true` when running more than one backend replica.
- [ ] Database backups and connection pool sizing (`DB_POOL_SIZE`).
- [ ] Log aggregation; the app logs errors without request bodies or credentials.
- [ ] Terminate TLS in front of the API and the frontend.
