# Chronos

![CI](https://github.com/archi215/chronos/actions/workflows/ci.yml/badge.svg)

A distributed job scheduler and background task queue built on PostgreSQL and Redis.
Multiple workers pull jobs concurrently, crashed workers' jobs are recovered automatically, and
duplicate submissions are ignored.

## Features
- Immediate, delayed, priority and cron jobs
- At-least-once delivery with lease-based recovery and lease heartbeats for long jobs
- Retries with exponential backoff and jitter; dead-letter state after max attempts
- Idempotent submission via idempotency keys
- Hashed API keys, per-key Redis rate limiting, tenant isolation
- Prometheus metrics: throughput, failures, duration, queue depth

## Architecture
```
Client -> REST API (Spring Boot) -> PostgreSQL (jobs: source of truth)
                                 -> Redis (rate limits)
Workers (N instances): claim with SELECT ... FOR UPDATE SKIP LOCKED -> run handler -> ack / fail
Reaper: re-queues jobs whose lease expired      Cron promoter: creates jobs from schedules
```

### Job lifecycle
```
PENDING -> RUNNING -> SUCCEEDED
   ^          |-- fail, attempts left --> PENDING (run_at = now + backoff)
   |          |-- fail, no attempts   --> DEAD
   '----------'-- lease expired       --> PENDING or DEAD
PENDING -> CANCELLED
```

## Delivery guarantees and trade-offs
- **At-least-once, not exactly-once.** If a worker dies mid-job, the job runs again, so handlers must be idempotent.
- Acks are **fenced** (`locked_by = worker`): a worker whose lease expired cannot overwrite a newer attempt's result.
- Postgres as the queue gives transactional enqueueing and no extra infrastructure, but caps throughput versus a log-based broker.
- Rate limiting uses a **fixed window**, which allows up to 2x bursts across a window boundary.
- Missed cron runs are skipped (one catch-up run), not backfilled.

## Quick start
```bash
docker compose up -d
./mvnw spring-boot:run
curl -X POST localhost:8080/admin/keys -H "Content-Type: application/json" \
  -H "X-Admin-Key: dev-admin" -d '{"tenant":"acme","rateLimitPerMin":60}'
curl -X POST localhost:8080/v1/jobs -H "Content-Type: application/json" \
  -H "X-API-Key: <your key>" -d '{"queue":"default","payload":{"hello":"world"}}'
```
Set `CHRONOS_ADMIN_KEY` to a real secret outside local development.

## API
| Method | Path | Purpose |
|---|---|---|
| POST | /v1/jobs | Submit a job (201 created, 200 if idempotency key already used) |
| GET | /v1/jobs/{id} | Job status |
| DELETE | /v1/jobs/{id} | Cancel a pending job |
| POST/GET/DELETE | /v1/schedules | Cron schedules (6-field cron, UTC) |
| POST | /admin/keys | Create an API key (admin key required) |
| GET | /actuator/prometheus | Metrics |

## Testing
JUnit 5 with Testcontainers against real PostgreSQL and Redis. Key tests: 1,000 jobs across
10 concurrent claimers with no duplicates; crash recovery and fenced late acks; retry exhaustion;
idempotent submit under 20 threads; concurrent cron promoters creating one job per fire time;
heartbeat keeping a long job from being reaped.

## Benchmarks
Apple M4, 16 GB, single instance, Postgres in Docker, no-op handler. See [docs/benchmarks.md](docs/benchmarks.md).
- Submit: **~3,500 req/s**, p95 **~9 ms**, 0% errors (median of 3 runs)
- End-to-end processing: **~550 jobs/s**
- Accepted jobs equalled stored jobs in every reconciled run

## Limitations and future work
- Single Postgres is the bottleneck and single point of failure
- Sliding-window or token-bucket rate limiting
- Cache API-key lookups
- Optional dashboard UI