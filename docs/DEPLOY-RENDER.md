# Deploying Ratvic on Render

Do Docker web services, ek Postgres database aur ek Key Value (Redis). Frontend `/api` ko API service par
proxy karta hai, is liye browser sirf ek hi origin se baat karta hai — CORS setup ki zaroorat nahi.

## 0. Apne managed services (Neon + Upstash) ke saath

Agar Postgres Neon se aur Redis Upstash/Redis Cloud se le rahe hain, to sirf **do env vars** kaafi hain —
`DATABASE_URL` aur `REDIS_URL`. Code dono ko khud parse karta hai:

```
DATABASE_URL=postgresql://neondb_owner:npg_xxx@ep-cool-name-123456.eu-central-1.aws.neon.tech/neondb?sslmode=require
REDIS_URL=rediss://default:AXxx@eu1-example.upstash.io:6379
```

- `postgres://` / `postgresql://` → JDBC URL + username + password me convert hota hai (`sslmode`, extra
  parameters waise hi pass hote hain).
- `redis://` / `rediss://` → host, port, username, password aur **TLS** set hote hain. `default` username
  automatically skip hota hai kyunki purane Redis use nahi samajhte.
- Agar `REDIS_HOST`/`REDIS_PORT` bhi diye hain to URL wale values jeet jaate hain (URL baad me padha jaata hai).

Neon tips:
- **Pooled** connection string (`...-pooler...`) use karein agar aap ek se zyada backend instance chalayenge;
  Render par single instance ke liye direct string bhi theek hai.
- Neon par `sslmode=require` rakhein — app usi ke saath connect karti hai.
- Neon free tier idle par suspend hota hai; pehla request ~1 s slow ho sakta hai.

Upstash tips:
- `rediss://` (TLS) copy karein, `redis://` nahi.
- `CACHE_REDIS_ENABLED=true` aur `RATE_LIMIT_REDIS_ENABLED=true` set karein, warna in-memory fallback chalega
  (single instance ke liye theek, multi-instance ke liye nahi).
- Redis down ho jaye to app crash nahi hoti: cache miss maan leti hai aur rate limit fail-open rehta hai.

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
| `RESEND_API_KEY` | `re_...` (resend.com se) | email verification link bhejne ke liye |
| `EMAIL_FROM` | `Ratvic <noreply@yourdomain.com>` | Resend me verified domain hona chahiye |
| `APP_URL` | `https://<frontend-host>` | verification link isi base par banti hai |
| `APP_ENCRYPTION_KEY` | `openssl rand -base64 32` | users ki apni API keys encrypt karne ke liye |
| `OPENAI_API_KEY` | `sk-...` | OpenAI models enable (optional: user apni key Settings me daal sakta hai) |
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

## 3b. Email verification

`RESEND_API_KEY` set hone par register karte hi verification mail jaata hai; link
`APP_URL/verify-email?token=...` par khulta hai (24 ghante valid). Mail na bhej paane par API
`transportConfigured: false` batati hai aur app link ko log karti hai — fake "sent" nahi bolti.

Bina Resend ke bhi app chalti hai (dev me link logs me milta hai). Resend par domain verify karke
`EMAIL_FROM` usi domain se rakhein, warna delivery fail hoti hai.

### Sending domain: kaun sa use kar sakte hain

| Domain | Chalega? | Kyun |
|---|---|---|
| `*.vercel.app` (aapka app URL) | **Nahi** | Vercel ka domain hai, DNS records aap nahi badal sakte — Resend verify nahi kar payega |
| `*.onrender.com` | **Nahi** | Wahi wajah, Render ka domain hai |
| `ai.ratvic.com` (aapne add kiya) | Haan, **jab aapka ho** | Domain kharidne ke baad registrar/Cloudflare me SPF/DKIM laga kar verify karein |
| Apna koi bhi domain | Haan | Cloudflare free DNS, 10-30 min me verify |
| Gmail address (SMTP) | Haan, aaj hi | Domain ki zaroorat nahi, App Password se `smtp.gmail.com` |
| Resend test sender (`onboarding@resend.dev`) | Sirf apne email par | Account owner ke address ke alawa kisi ko deliver nahi hota |

Domain kharidna ho to: `.com` ~₹800/saal, `.in` ~₹500/saal. DNS ke liye Cloudflare free hai.

### GoDaddy se liya domain Resend par verify karna (step by step)

`ratvic.in` jaise domain ke saath 10-15 minute me ho jaata hai:

1. **Resend -> Domains -> Add domain** -> `ratvic.in` (root domain use karein, subdomain se aasan hai).
   Agar pehle `ai.ratvic.com` add kiya tha aur verify nahi hua, usse ignore ya delete kar dein.
2. Resend 3 records deta hai — **GoDaddy -> ratvic.in -> DNS -> Add New Record** me ek-ek karke daalein:

   | Type | Name (GoDaddy me) | Value | TTL |
   |---|---|---|---|
   | MX | `send` | `feedback-smtp.<region>.amazonses.com` (priority 10) | 1 hour |
   | TXT | `send` | `v=spf1 include:amazonses.com ~all` | 1 hour |
   | TXT | `resend._domainkey` | Resend ka DKIM public key (`p=MIGf...`) | 1 hour |

   Resend jo exact naam/value deta hai **wahi** copy karein — region aur key har account me alag hote hain.
   GoDaddy me `Name` field me sirf `send` likhna hai, `send.ratvic.in` nahi.
3. Resend me **Verify DNS records** dabaein. Status **Verified** hone ka intezaar karein (kabhi 5 min, kabhi 1 ghanta).
4. Render -> `ratvic-api` -> Environment:

   | Variable | Value |
   |---|---|
   | `EMAIL_FROM` | `Ratvic <noreply@ratvic.in>` |
   | `RESEND_API_KEY` | `re_...` |
   | `APP_URL` | `https://ratvic.in` (ya jahan frontend chal raha ho) |

5. Save -> redeploy. Register karein: OTP mail `noreply@ratvic.in` se aayega.
6. Confirm: `GET /api/v1/admin/provider-health` -> `email.transport = "resend"`, `email.testSender = false`.

**Dhyan rakhein:** GoDaddy ka default "parked page" A record email ko nahi rokta, is liye use chhedne ki
zaroorat nahi. Sirf upar wale 3 records add karein. Agar `send` naam ka record pehle se ho to usse replace karein.

### Subdomain (`ai.ratvic.in`) par email + app

Root ke bajaye subdomain use karna bilkul theek hai — Resend usi tarah verify karta hai, bas GoDaddy me
record ke **Name** field me subdomain judna chahiye:

1. **Resend -> Domains -> Add domain** -> `ai.ratvic.in`.
2. Jo 3 records Resend de, unhe **GoDaddy -> ratvic.in -> DNS** me is tarah daalein (GoDaddy me naam root
   domain ke **saamne** ka hissa hota hai):

   Resend ka current setup **CNAME** wala hai (purane accounts me MX + TXT dikh sakta hai):

   | Type | GoDaddy Name | Value |
   |---|---|---|
   | TXT | `resend._domainkey.ai` | DKIM public key (`p=MIGfMA...QIDAQAB`) |
   | CNAME | `rsend.ai` | `rsend-ap...mta.net` |
   | CNAME | `send.ai` | `send.for...mta.net` |
   | TXT (recommended) | `_dmarc.ai` | `v=DMARC1; p=none;` |

   Yani `send.ai.ratvic.in` ke liye Name = `send.ai`, `resend._domainkey.ai.ratvic.in` ke liye
   Name = `resend._domainkey.ai`, aur `_dmarc.ai.ratvic.in` ke liye Name = `_dmarc.ai`.
   GoDaddy me `ratvic.in` dobara likhne ki zaroorat nahi.

   DKIM value 300+ characters ki hoti hai — GoDaddy usse khud tod deta hai, bas poora paste karein (spaces
   ya quotes add na karein). Root par pehle se `_dmarc` record hai (GoDaddy ka default); subdomain ka
   `_dmarc.ai` usse alag hai, dono saath reh sakte hain.
3. Resend me **Verify** -> status **Verified**.
4. Render -> `ratvic-api` -> Environment:

   | Variable | Value |
   |---|---|
   | `EMAIL_FROM` | `Ratvic <noreply@ai.ratvic.in>` |
   | `APP_URL` | `https://ai.ratvic.in` |
   | `CORS_ALLOWED_ORIGINS` | `https://ai.ratvic.in` |

5. Vercel -> project -> **Domains** -> `ai.ratvic.in` add karein. Vercel jo record de (aam taur par
   `CNAME ai -> cname.vercel-dns.com`), wahi GoDaddy me add karein. Root `ratvic.in` ko Vercel par
   redirect kar dein to purana URL bhi kaam karega.
6. `GET /api/v1/admin/provider-health` -> `email.from = "Ratvic <noreply@ai.ratvic.in>"`, `testSender = false`.

### Turant chalu karne ka rasta: SMTP (bina domain verify kiye)

Transport order: **SMTP -> Resend -> log**. SMTP set karte hi Resend skip ho jaata hai.

| Variable | Gmail example |
|---|---|
| `SMTP_HOST` | `smtp.gmail.com` |
| `SMTP_PORT` | `587` |
| `SMTP_USERNAME` | `you@gmail.com` |
| `SMTP_PASSWORD` | 16-char App Password (2FA on karke generate karein) |
| `SMTP_STARTTLS` | `true` |
| `EMAIL_FROM` | `Ratvic <you@gmail.com>` (username se match kare) |

### Email config check

`GET /api/v1/admin/provider-health` (ADMIN) ka `email` field:

```json
{ "transport": "resend", "configured": true, "from": "Ratvic <onboarding@resend.dev>", "testSender": true }
```

`testSender: true` matlab abhi Resend ke test sender par hain — sirf apne account email par mail jayega.
Startup log me bhi is baare me `WARN` aata hai.

**Mail nahi aa raha? Teen sabse common wajah:**

1. **Email address hi deliverable nahi hai** — `abc@123.com`, `test@test`, `ravi@localhost` jaise addresses par
   koi mail nahi ja sakta. Real domain (Gmail, Outlook, college/company) use karein.
2. **`EMAIL_FROM` verified domain se nahi hai** — Resend ka default `onboarding@resend.dev` **sirf aapke apne
   Resend account ke email** par bhejta hai. Apna domain verify karein (Resend → Domains → Add domain, DNS
   records) phir `EMAIL_FROM=Ratvic <noreply@yourdomain.com>`.
3. **`RESEND_API_KEY` set nahi** — tab app mail bhejti hi nahi; register response me
   `verification.sent=false` aur `message` aata hai, aur UI wahi dikhata hai (fake "sent" nahi).

## 3c. Users ki apni API key (BYOK)

Har user Settings -> **Your API keys** me apni provider key daal sakta hai. Key AES-GCM se encrypt hoke
DB me jaati hai, sirf aakhri 4 characters wapas dikhte hain, aur us user ke requests me wahi key use hoti hai
(server key fallback rehti hai). Isliye aapko har provider ki key server par daalna zaroori nahi — ek bhi
provider key ke bina app chalti hai, bas model tab tak disabled dikhega jab tak user apni key na daale.

`APP_ENCRYPTION_KEY` set karein, warna key JWT_SECRET se derive hoti hai — JWT_SECRET badalne par stored keys
decrypt nahi hongi (user ko dobara save karni padegi).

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
