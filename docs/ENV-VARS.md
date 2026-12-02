# Environment variables — poora reference

Har variable ke saath example, kahan se milega, aur zaroori hai ya nahi. `.env.example` copy karke `.env`
banayein, ya Render dashboard me ek-ek karke paste karein.

Legend: **Z** = zaroori, **R** = recommended, **O** = optional.

## 1. Database (Neon / Render Postgres / local)

| Variable | Example | Kahan se | |
|---|---|---|---|
| `DATABASE_URL` | `postgresql://neondb_owner:npg_xxx@ep-cool-123.eu-central-1.aws.neon.tech/neondb?sslmode=require` | Neon → Dashboard → Connection string | **Z** |
| `DATABASE_USER` | `ratvic` | sirf local/compose ke liye (URL se aa jaata hai) | O |
| `DATABASE_PASSWORD` | `ratvic` | sirf local/compose | O |
| `DB_POOL_SIZE` | `10` | aap decide karein | O |

`postgres://` aur `postgresql://` dono chalte hain, `?sslmode=require` waise hi pass hota hai.

## 2. Redis (Upstash / Redis Cloud / Render Key Value)

| Variable | Example | Kahan se | |
|---|---|---|---|
| `REDIS_URL` | `rediss://default:AXxxYYY@eu1-example.upstash.io:6379` | Upstash → Details → Endpoint (`rediss://`) | **Z** |
| `REDIS_HOST` | `localhost` | manual setup (URL na ho to) | O |
| `REDIS_PORT` | `6379` | manual setup | O |
| `REDIS_USERNAME` | `default` | manual setup | O |
| `REDIS_PASSWORD` | `AXxxYYY` | manual setup | O |
| `REDIS_TLS` | `true` | `rediss://` ke bina manual TLS | O |
| `CACHE_REDIS_ENABLED` | `true` | — | **R** |
| `RATE_LIMIT_REDIS_ENABLED` | `true` | — | **R** |
| `REDIS_HEALTH_ENABLED` | `false` | — | O |
| `CACHE_MODEL_TTL` | `300` | seconds | O |
| `CACHE_SEARCH_TTL` | `600` | seconds | O |
| `CACHE_USAGE_TTL` | `30` | seconds | O |

Redis down ho jaye to app crash nahi hoti — cache miss + rate limit fail-open.

## 3. Security

| Variable | Example | Kahan se | |
|---|---|---|---|
| `JWT_SECRET` | `openssl rand -base64 48` ka output | khud generate karein | **Z** |
| `APP_ENCRYPTION_KEY` | `openssl rand -base64 32` | khud generate (users ki API keys encrypt hoti hain) | **Z** |
| `ACCESS_TOKEN_TTL` | `PT15M` | aap | O |
| `REFRESH_TOKEN_TTL` | `P7D` | aap | O |
| `REFRESH_COOKIE_NAME` | `aw_refresh` | aap | O |
| `REFRESH_COOKIE_SECURE` | `true` | Render/HTTPS par `true` | **R** |
| `CORS_ALLOWED_ORIGINS` | `https://ratvic-web.onrender.com` | aapka frontend URL | **Z** |
| `RATE_LIMIT_ENABLED` | `true` | aap | O |
| `RATE_LIMIT_AUTH` | `20` | per minute per IP | O |
| `RATE_LIMIT_CHAT` | `60` | per minute per user | O |
| `RATE_LIMIT_SEARCH` | `20` | per minute per user | O |

## 4. AI providers (server-side keys — optional, user apni bhi daal sakta hai)

| Variable | Example | Kahan se | |
|---|---|---|---|
| `OPENAI_API_KEY` | `sk-proj-...` | platform.openai.com → API keys | O |
| `ANTHROPIC_API_KEY` | `sk-ant-api03-...` | console.anthropic.com → API keys | O |
| `GOOGLE_AI_API_KEY` | `AIzaSy...` | aistudio.google.com → Get API key | O |
| `DEEPSEEK_API_KEY` | `sk-...` | platform.deepseek.com → API keys | O |
| `XAI_API_KEY` | `xai-...` | console.x.ai → API keys | O |
| `MISTRAL_API_KEY` | `...` | console.mistral.ai → API keys | O |
| `GROQ_API_KEY` | `gsk_...` | console.groq.com → API keys | O |

**Kisi bhi doosre provider ke liye env var nahi chahiye** — user Settings -> Your API keys me "Add any
OpenAI-compatible API" se khud add kar sakta hai (name + base URL + model id + key). Sirf tab env var chahiye
jab aap server-level default dena chahein.

Per-provider tuning (optional): `OPENAI_BASE_URL`, `OPENAI_TIMEOUT`, `ANTHROPIC_BASE_URL`,
`ANTHROPIC_TIMEOUT`, `GOOGLE_AI_BASE_URL`, `GOOGLE_AI_TIMEOUT`, `DEEPSEEK_BASE_URL`, `DEEPSEEK_TIMEOUT`,
`XAI_BASE_URL`, `XAI_TIMEOUT`, `MISTRAL_BASE_URL`, `MISTRAL_TIMEOUT`, `GROQ_BASE_URL`, `GROQ_TIMEOUT`.

## 5. Search provider (Search mode + Discover ke liye zaroori)

| Variable | Example | Kahan se | |
|---|---|---|---|
| `SEARCH_PROVIDER` | `serper` (`tavily` \| `brave`) | aap chunein | **Z** |
| `SERPER_API_KEY` | `abc123...` | serper.dev → API key | **Z** (ek hi chahiye) |
| `TAVILY_API_KEY` | `tvly-...` | tavily.com → API keys | O |
| `BRAVE_SEARCH_API_KEY` | `BSA...` | api.search.brave.com → Subscriptions | O |
| `SEARCH_MAX_RESULTS` | `6` | aap | O |

## 6. Email (verification link + OTP)

| Variable | Example | Kahan se | |
|---|---|---|---|
| `RESEND_API_KEY` | `re_123abc...` | resend.com → API Keys | **Z** |
| `EMAIL_FROM` | `Ratvic <noreply@yourdomain.com>` | Resend me verified domain | **Z** |
| `APP_URL` | `https://ratvic-web.onrender.com` | aapka frontend URL | **Z** |
| `RESEND_BASE_URL` | `https://api.resend.com` | default theek hai | O |
| `SMTP_HOST` | `smtp.gmail.com` | SMTP transport (Resend se pehle try hota hai) | O |
| `SMTP_PORT` | `587` | | O |
| `SMTP_USERNAME` | `you@gmail.com` | | O |
| `SMTP_PASSWORD` | Gmail App Password | 2FA on karke generate karein | O |
| `SMTP_STARTTLS` | `true` | | O |

SMTP ya Resend — **ek** chahiye. Dono set hain to SMTP jeetta hai.

Bina `RESEND_API_KEY` app chalti hai — mail nahi jaata, link logs me aata hai, aur API
`transportConfigured: false` batati hai.

## 7. Chat behaviour

| Variable | Example | | |
|---|---|---|---|
| `CHAT_TOKEN_BUDGET` | `6000` | history trim budget (tokens) | O |
| `CHAT_HISTORY_LIMIT` | `30` | max messages from history | O |
| `CHAT_MAX_TOKENS` | `2048` | response cap | O |
| `CHAT_TEMPERATURE` | `0.7` | 0–2 | O |

## 8. Artifacts + runtime

| Variable | Example | | |
|---|---|---|---|
| `ARTIFACT_STORAGE_DIR` | `/data/artifacts` | disk mount path | **R** |
| `ARTIFACT_MAX_BYTES` | `26214400` | 25 MB | O |
| `ARTIFACT_LINK_TTL` | `PT2H` | signed viewer link | O |
| `PORT` | Render khud deta hai | — | auto |
| `SERVER_PORT` | `8080` | local | O |
| `LOG_LEVEL` | `INFO` | `DEBUG` for troubleshooting | O |

## 9. Frontend (`ratvic-web`)

| Variable | Example | Kahan se | |
|---|---|---|---|
| `BACKEND_INTERNAL_URL` | `http://ratvic-api:8080` ya `ratvic-api.onrender.com` | Render service ka host:port | **Z** |
| `NEXT_PUBLIC_API_BASE_URL` | *(khaali)* | sirf tab jab browser direct API call kare | O |

## 10. Compose-only (local Docker)

`DATABASE_NAME`, `POSTGRES_PORT`, `POSTGRES_HOST` — sirf `docker-compose.yml` ke liye.

## 11. Copy-paste minimal set (Render, Neon + Upstash)

```
DATABASE_URL=postgresql://user:pass@ep-xxx.neon.tech/neondb?sslmode=require
REDIS_URL=rediss://default:pass@eu1-xxx.upstash.io:6379
JWT_SECRET=<openssl rand -base64 48>
APP_ENCRYPTION_KEY=<openssl rand -base64 32>
APP_URL=https://ratvic-web.onrender.com
CORS_ALLOWED_ORIGINS=https://ratvic-web.onrender.com
RESEND_API_KEY=re_xxx
EMAIL_FROM=Ratvic <noreply@yourdomain.com>
SEARCH_PROVIDER=serper
SERPER_API_KEY=xxx
CACHE_REDIS_ENABLED=true
RATE_LIMIT_REDIS_ENABLED=true
REFRESH_COOKIE_SECURE=true
ARTIFACT_STORAGE_DIR=/data/artifacts
LOG_LEVEL=INFO
```
