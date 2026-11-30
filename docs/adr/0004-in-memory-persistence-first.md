# ADR-0004: In-memory persistence for MVP

- Status: Proposed
- Date: 2026-11-30

## Decision
`InvestigationStore` interface with a `ConcurrentHashMap` implementation. State is lost on restart, and that is documented. Postgres (already present from M4 for pgvector) can back the store in M6, along with idempotency keys.

## Consequences
No database in M1–M3, so the first milestones need no Docker. Concurrency is handled by updating aggregates through a single store method.
