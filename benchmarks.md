# Benchmarks

Machine: Apple M4, 16 GB. Postgres 16 and Redis 7 in Docker on the same machine.
Config: 1 Chronos instance, 32 worker slots, 40 DB connections, handler = no-op.
Load: k6, 20 virtual users, 30 s, POST /v1/jobs.

| Metric | Run 1 | Run 2 | Run 3 | Median |
|---|---|---|---|---|
| Submit throughput (req/s) | 3,520 | 3,530 | 3,185 | 3,520 |
| Submit p95 latency (ms) | 9.2 | 8.58 | 10.09 | 9.2 |
| Failed requests | 0% | 0% | 0% | 0% |
| Accepted = stored | yes | yes | yes | yes |
| End-to-end processing (jobs/s) | | | | |

Caveats: single machine; k6, the app, Postgres and Redis share CPU; the rate limit was
set very high; the handler does no work, so this measures Chronos overhead, not real workloads.
Numbers are indicative, not production capacity.