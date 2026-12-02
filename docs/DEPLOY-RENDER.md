# Deploying Ratvic on Render

Do Docker web services, ek Postgres database aur ek Key Value (Redis). Frontend `/api` ko API service par
proxy karta hai, is liye browser sirf ek hi origin se baat karta hai — CORS setup ki zaroorat nahi.

## 1. Blueprint (sabse fast)

1. Repo GitHub par push ho chuka hai (ho gaya).
2. Render Dashboard -> **New -> Blueprint** -> repo select -> **Apply**.
3. `render.yaml` ye banata hai:
   - `ratvic-db` (Postgres, free)
   - `ratvic-cache` (Key Value / Redis, free)
   - `ratvic-api` (Docker, `backend/Dockerfile`, health check `/actuator/health`, 1 GB disk `/data`)
   - `ratvic-web` (Docker, `frontend/Dockerfile`, health check `/login`)
4. Jin services par `sync: false` likha hai, unme secret values paste karein (list section 3 me).
5. Dono services live hone ke baad **ratvic-api** par `CORS_ALLOWED_ORIGINS` = frontend URL
   (jaise `https://ratvic-web.onrender.com`) set karke redeploy karein.

## 2. Manual (sirf dashboard se)

| Service | Type | Settings |
|---|---|---|
| `ratvic-api` | Web Service -> Docker | Root dir `backend`, Dockerfile `backend/Dockerfile`, health check `/actuator/health`, disk `/data` (1 GB) |
| `ratvic-web` | Web Service -> Docker | Root dir `frontend`, Dockerfile `frontend/Dockerfile`, health check `/login` |
| `ratvic-db` | PostgreSQL | koi bhi plan; **Internal** connection string copy karein |
| `ratvic-cache` | Key Value | koi bhi plan; host + port copy karein |

Backend `PORT` padhta hai (Render inject karta hai) aur `DATABASE_URL` me `postgres://...` aur
`jdbc:postgresql://...` dono chalta hai — internal connection string waise hi paste kar sakte hain.

## 3. Environment variables

### ratvic-api (backend)

| Variable | Value | Kaam |
|---|---|---|
| `DATABASE_URL` | Render Postgres **Internal** connection string (`postgres://...`) | automatic JDBC me convert hota hai |
| `JWT_SECRET` | 48+ random chars (`openssl rand -base64 48`) ya blueprint se generate | token signing; 32 bytes se chhota ho to app start nahi hoti |
| `CACHE_REDIS_ENABLED` | `true` | shared model/search cache |
| `RATE_LIMIT_REDIS_ENABLED` | `true` | rate limit sab instances me shared |
| `REDIS_HOST` / `REDIS_PORT` | Key Value host/port | cache + limits |
| `REFRESH_COOKIE_SECURE` | `true` | HTTPS par refresh cookie |
| `ARTIFACT_STORAGE_DIR` | `/data/artifacts` | PDF/Word/PPT files (disk mount) |
| `CORS_ALLOWED_ORIGINS` | `https://<frontend-host>` | sirf tab chahiye jab browser direct API call kare |
| `OPENAI_API_KEY` | `sk-...` | OpenAI models enable |
| `ANTHROPIC_API_KEY` / `GOOGLE_AI_API_KEY` / `DEEPSEEK_API_KEY` / `XAI_API_KEY` / `MISTRAL_API_KEY` / `GROQ_API_KEY` | optional | extra providers |
| `SEARCH_PROVIDER` | `serper` (ya `tavily`, `brave`) | kaunsa search API |
| `SERPER_API_KEY` / `TAVILY_API_KEY` / `BRAVE_SEARCH_API_KEY` | ek chahiye | AI Search, Discover, grounded chat |
| `LOG_LEVEL` | `INFO` | logging |

Optional tuning: `ACCESS_TOKEN_TTL`, `REFRESH_TOKEN_TTL`, `RATE_LIMIT_AUTH`, `RATE_LIMIT_CHAT`,
`RATE_LIMIT_SEARCH`, `CHAT_TOKEN_BUDGET`, `SEARCH_MAX_RESULTS`, `ARTIFACT_LINK_TTL`.

### ratvic-web (frontend)

| Variable | Value | Kaam |
|---|---|---|
| `BACKEND_INTERNAL_URL` | `http://<api-internal-host>:<port>` ya sirf `host:port` | `/api` proxy kahan forward kare |
| `NEXT_PUBLIC_API_BASE_URL` | **khaali chhodein** | browser same origin use karta hai |

## 4. Pehle deploy ke baad

1. `https://<frontend>/diagnose` kholein — sab rows `401 · application/json` aur backend `reachable`.
2. Account banayein, **Search** mode me ek sawaal poochhein.
3. Models khaali lage to: model menu -> **Refresh model catalog**, ya
   `POST https://<api>/api/v1/models/refresh`.

## 5. Render par dhyan rakhne wali baatein

- **Free Postgres** 30 din baad expire hota hai — pehle dump le lein.
- **Free Key Value** cache ke liye theek hai; sleep ho jaye to app cache miss maan leti hai.
- **Disk** paid plan par milta hai; bina disk artifacts redeploy par ud jaate hain.
- **Cold start**: free web service idle hone par so jaati hai, pehla request ~30 s le sakta hai.
- `REFRESH_COOKIE_SECURE=true` rakhein (Render HTTPS deta hai).
