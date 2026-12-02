# Designing Ratvic for 1M requests per second

**Status: design document. None of this is implemented.** The shipped system is a modular monolith that
serves a single deployment comfortably; this document describes what would have to change to absorb 1M RPS,
why the AI path cannot be scaled like a normal read API, and the staged path from here to there.

---

## 1. What 1M RPS actually means

| Metric | Value |
|---|---|
| Requests | 1,000,000 / s ≈ 60,000,000 / min |
| Peak factor | ×2 → 2,000,000 / s at burst |
| Average JSON request | ~6 KB in, ~4 KB out |
| Raw egress | ~4 GB/s ≈ 32 Gbit/s (plus SSE streams) |
| Concurrency for SSE | 5% of traffic streaming → ~100,000 open streams at ~10 KB/s each |
| Auth checks | 1M / s JWT verifications (cheap, stateless) |
| Database reads | whatever is not cached — this is the design lever |

For context: 1M RPS is roughly the entire traffic of a large CDN edge, not a web app. It is achievable only
with a stateless edge, aggressive caching and sharding — and, for the AI paths, by decoupling request
acceptance from model generation.

## 2. The uncomfortable truth about the AI path

A model call takes 300 ms–30 s and costs money per token. At 1M RPS you cannot call a provider 1M times per
second; the providers themselves are the ceiling. So the target is **not** "1M model calls per second", it is:

| Path | Target | Mechanism |
|---|---|---|
| Static/API reads (history, models, artifacts metadata) | 900k RPS | edge cache + read replicas |
| Search retrieval | 60k RPS | provider pools + result cache + coalescing |
| Model completions | 2–5k RPS | queue + provider pool + budgets |
| Streaming streams | 100k concurrent | dedicated SSE gateways |

Everything else is admission control: rate limits, quotas, queues and cache hit rate.

## 3. Target topology

```
                    ┌──────────────┐
   clients ────────▶│ Anycast edge │  TLS, WAF, L7 rate limit, JWT verify (JWKS, cached)
                    └──────┬───────┘
                           │
             ┌─────────────┼──────────────┐
             ▼             ▼              ▼
     ┌──────────────┐ ┌───────────┐ ┌──────────────┐
     │ API Gateway  │ │ SSE fleet │ │ Static/edge  │
     │ (stateless)  │ │ (100k)    │ │ cache (CDN)  │
     └──────┬───────┘ └─────┬─────┘ └──────────────┘
            │               │
    ┌───────┴───────┬───────┴────────┬───────────────┐
    ▼               ▼                ▼               ▼
┌─────────┐   ┌───────────┐   ┌────────────┐  ┌──────────────┐
│ Redis   │   │ Kafka     │   │ Postgres   │  │ Provider pool│
│ cluster │   │ (events)  │   │ sharded +  │  │ (LLM/search) │
│ (cache, │   │           │   │ replicas   │  │ + circuit    │
│ limits) │   │           │   │            │  │   breakers   │
└─────────┘   └───────────┘   └────────────┘  └──────────────┘
```

### 3.1 Edge
- Anycast + regional PoPs; TLS terminates close to the user.
- JWT verified at the edge against cached JWKS — no per-request call to the auth service.
- L7 rate limiting per API key/IP with a token bucket in local memory, reconciled with Redis counters.
- Response caching for `GET /models`, `/models/providers`, artifact metadata: `Cache-Control: public,
  max-age=300` + ETag; cache hit target ≥ 95%.

### 3.2 Stateless API gateways
- Horizontally scaled, no local state; sessions are tokens, not server memory.
- p99 budget: 5 ms of application work, everything else cached or delegated.
- Write path (conversations, messages) goes through Kafka, not directly to Postgres — see 3.5.

### 3.3 SSE fleet
- Streaming is a different workload from request/response: long-lived connections, small frames.
- Each node holds ~10k connections (10 nodes → 100k) with an event-loop server (Netty/Undertow, not a
  thread per connection). Memory ≈ 20 KB/connection → ~200 MB per node.
- Frames are published to Redis pub/sub or a per-connection queue keyed by stream id, so any node can serve
  a reconnecting client (`Last-Event-ID` replay from a short ring buffer).
- Heartbeat every 15 s; idle timeout 5 min; automatic resume.

### 3.4 Cache
- **L1**: in-process (Caffeine) for hot model catalogs and provider status, 60 s.
- **L2**: Redis cluster, sharded by key hash, ~5M ops/s across the ring.
- **L3**: CDN for public GETs.
- Keys: `models:*`, `providers:*`, `search:{provider}:{vertical}:{hash}`, `usage:{user}`.
- Invalidation: versioned keys (`models:v7`) — bump the version instead of scanning; TTLs as a safety net.
- Search results dominate: a 60% hit rate at 60k RPS removes 36k provider calls per second.

### 3.5 Write path
- `POST /messages` publishes an event; consumers batch-insert into Postgres (10k rows per batch).
- Postgres is partitioned by `user_id` hash into 64 shards across N clusters; each shard has 1 writer and
  2–3 read replicas.
- Read-your-writes: the API gateway reads the just-written message from Redis for 30 s.
- Artifacts go to S3-compatible object storage, never through the database.

### 3.6 Provider pool
- Per-provider connection pools with concurrency caps sized to the provider's rate limit.
- Circuit breakers + bulkheads: one provider failing must not consume the fleet's threads.
- **Request coalescing**: identical `(model, prompt hash)` in-flight requests share one upstream call.
- Token budgets enforced per user/tenant per minute; over-budget requests are queued, then shed.
- Retries only on idempotent failures, with jitter and a hard cap of 1 retry.

## 4. Cost and capacity maths

| Item | Assumption | Result |
|---|---|---|
| Gateway nodes | 20k RPS per 8-vCPU node at 5 ms | 50 nodes for 1M RPS (×1.5 headroom) |
| SSE nodes | 10k connections each | 10–15 nodes |
| Redis | 200k ops/s per shard | 8 shards for cache + limits |
| Postgres writes | 50k msg/s batched | 8 shard clusters |
| Model spend | 2% of traffic reaches a model, ~1.2k tokens average | ~24k model calls/s — **above any provider**; budget enforcement, not capacity, is the limiter |
| Egress | 4 GB/s | CDN offload + compression (Brotli) for JSON |

The model line is the honest constraint: at 1M RPS the product must cap AI usage per tenant and make cached
answers the default for repeated questions.

## 5. Reliability

- **SLOs**: availability 99.95%, p99 API latency 120 ms, first SSE token p95 900 ms (provider-dependent).
- **Degradation ladder**: cache-only answers → queued generation → 429 with `Retry-After` → read-only mode.
- **Backpressure** everywhere: bounded queues, `429` before memory exhaustion, SSE shedding by tier.
- **Idempotency keys** on all POSTs so retries do not duplicate messages or artifacts.
- **Observability**: RED metrics per route, per-provider latency/error rates, cache hit ratio, queue depth,
  stream count, token spend. Traces carry `conversationId`/`messageId`, never prompt content by default.

## 6. Migration path from the current codebase

| Phase | Change | Unlocks |
|---|---|---|
| 0 (now) | Modular monolith, Redis cache, rate limits, token budgets | ~200–500 RPS per instance |
| 1 | Stateless replicas behind a load balancer + Redis cache/limits shared | ~5k RPS |
| 2 | Read replicas, response caching, artifact storage to S3 | ~20k RPS |
| 3 | SSE fleet split out, Kafka write path, Postgres partitioning | ~200k RPS |
| 4 | Regional sharding, anycast edge, provider pool + coalescing | 1M RPS |

Each phase keeps the API contract; the monolith's modules already map onto the future services
(`orchestration` → stream service, `search` → retrieval service, `tools` → tool workers,
`artifacts` → document service), so the split is packaging, not redesign.

## 7. What is deliberately not in this repository

- No Kubernetes manifests, Terraform, Kafka consumers or sharding code.
- No benchmark numbers are claimed for this monolith; the table above is a design estimate.
- The implemented system is single-node by default and horizontally scalable only with Redis enabled.
