# Frontend on Vercel, backend on Render

Split deployment: Next.js on Vercel, Spring Boot on Render. The browser still talks to **one origin** — the
Vercel app — because `/api/*` is proxied server-side to the Render API. No CORS, no mixed content, and the
refresh cookie stays on the Vercel domain.

```
Browser ──https──► ratvic.vercel.app  ──/api/*──►  https://ratvic-api.onrender.com
                   (Next route handler, server side)
```

## 1. Backend pehle (Render)

Deploy the API exactly as in [DEPLOY-RENDER.md](DEPLOY-RENDER.md), with two values that change because the
frontend is now on Vercel:

| Variable | Value |
|---|---|
| `APP_URL` | `https://<your-app>.vercel.app` (verification links isi par jayenge) |
| `CORS_ALLOWED_ORIGINS` | `https://<your-app>.vercel.app` (safety net; proxy ke liye zaroori nahi) |
| `REFRESH_COOKIE_SECURE` | `true` |

Baaki wahi: `DATABASE_URL`, `REDIS_URL`, `JWT_SECRET`, `APP_ENCRYPTION_KEY`, `RESEND_API_KEY`, `EMAIL_FROM`,
`SEARCH_PROVIDER`, `SERPER_API_KEY`, `CACHE_REDIS_ENABLED=true`, `RATE_LIMIT_REDIS_ENABLED=true`,
`ARTIFACT_STORAGE_DIR=/data/artifacts` (disk ke saath).

Deploy hone ke baad `https://ratvic-api.onrender.com/actuator/health` → `UP` check karein.

## 2. Frontend (Vercel)

1. Vercel → **Add New → Project** → repo import karein.
2. **Root Directory**: `frontend` (ye monorepo hai; ye step chhodna sabse common galti hai).
3. Framework: Next.js (auto-detect). Build command / output default rakhein.
4. Environment Variables:

| Variable | Value |
|---|---|
| `BACKEND_INTERNAL_URL` | `https://ratvic-api.onrender.com` (full https URL) |
| `NEXT_PUBLIC_API_BASE_URL` | *(khaali chhodein)* |

`BACKEND_INTERNAL_URL` me **scheme zaroori** hai (`https://`). Bare `host:port` bhi chalta hai par tab proxy
`http://` maan leta hai, jo Render par redirect/HTTPS error dega.

5. Deploy. Phir `https://<your-app>.vercel.app/diagnose` kholein — backend `reachable` aur teeno POST/GET rows
   `401 JSON` honi chahiye.

## 3. Vercel ke do limit jo aapko pata hone chahiye

1. **Function duration**: streaming answer ek Vercel function me chalta hai. `maxDuration = 300` set hai
   (Pro plan tak). **Hobby plan par ~60s** ke baad function cut ho sakta hai — bahut lambi answer ya slow
   provider par stream beech me ruk sakta hai. Iske liye: chhota `CHAT_MAX_TOKENS` rakhein, ya frontend ko
   Render par hi host karein.
2. **Cold start**: Render free instance idle par so jaati hai. Pehla request 50 s tak le sakta hai, jo Vercel
   function timeout se takra sakta hai. Backend ko paid plan par rakhein, ya Render par ping karte rahein.

## 4. Cookies

Refresh cookie backend set karta hai (`Path=/api/v1/auth`, `HttpOnly`, `SameSite=Lax`, `Secure`). Proxy
`Set-Cookie` ko waise hi aage bhejta hai, is liye browser usse **Vercel domain** par store karta hai — refresh
same-site POST hai, is liye `SameSite=Lax` ke saath chalta hai. `REFRESH_COOKIE_SECURE=true` zaroori hai,
warna HTTPS par cookie drop ho jayegi.

## 5. Artifacts (PDF/Word/PPT) ka dhyan

Documents Render ke disk par bante hain aur signed link se serve hote hain. Link `/api/v1/artifacts/...` par
hai, to viewer bhi Vercel proxy se hi jaata hai — kaam karega. Bas Render par **disk** hona chahiye, warna
redeploy par files chali jayengi (free plan me disk nahi milta).

## 6. Checklist

- [ ] Render: `APP_URL` = Vercel URL, `REFRESH_COOKIE_SECURE=true`
- [ ] Vercel: Root Directory `frontend`
- [ ] Vercel: `BACKEND_INTERNAL_URL=https://<api>.onrender.com`
- [ ] `/diagnose` sab green
- [ ] Register → email me OTP → `/verify-email` par code daal ke verify
- [ ] Ek Search query → sources + citations
- [ ] Ek chat export → PDF viewer khulta hai
