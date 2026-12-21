# Login Rate Limiting: Multi-Instance Strategy

## Current implementation

`LoginRateLimiter` stores attempt counters in a single JVM `ConcurrentHashMap`.
It is effective only when a single application instance is running.

## Limitation

In a multi-instance or clustered deployment, each instance keeps its own counters.
An attacker can bypass the limit by distributing requests across instances.
Do not rely on this class for cross-instance protection.

## Safe production options (no new dependency without approval)

1. **Edge / gateway rate limiting (recommended):** enforce login rate limits at the
   reverse proxy, load balancer, or WAF (e.g. nginx `limit_req`, cloud WAF rules).
   This protects all instances uniformly and requires no application change.
2. **Sticky sessions + single instance for auth:** route `/api/v1/auth/login` to a
   single instance. Simple but reduces availability.
3. **Database-backed counters:** store attempt counts in a shared table with
   atomic increments. Adds DB load and latency; only consider if edge limiting
   is unavailable.
4. **Approved shared store:** introduce Redis (or equivalent) only after explicit
   approval. Would replace the in-memory map with a distributed counter.

## Current decision

No Redis or external dependency is introduced. Production deployments must use
option 1 (edge/gateway rate limiting) or accept per-instance limits. This is
documented as a known limitation.