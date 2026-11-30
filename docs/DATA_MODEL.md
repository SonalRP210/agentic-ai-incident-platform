# Data Model (proposed)

The MVP stores everything in memory behind `InvestigationStore`. The same model maps to Postgres tables in M6. Java types are records unless they hold mutable lifecycle state.

## Entities

```
Investigation 1 ── * Evidence
      │ 1 ── * Hypothesis ── * EvidenceRef (→ Evidence.id)
      │ 1 ── * Recommendation
      │ 1 ── * TraceEntry
      │ 1 ── 0..1 Review
```

| Entity | Fields |
|---|---|
| `Investigation` | `id` (`inv_` + random UUID hex), `correlationId`, `request` (record), `status`, `outcome`, `modelProvider`, `modelId`, `promptVersion`, `failure`, `createdAt`, `startedAt`, `completedAt`, `usage` |
| `Evidence` | `id` (`EV-n`, unique per investigation), `investigationId`, `tool`, `source`, `collectedAt`, `arguments` (sanitized), `payload` (sanitized, ≤ 8 KB), `summary`, `truncated` |
| `Hypothesis` | `rank`, `cause`, `category` (enum, see below), `rationale`, `evidenceIds[]`, `uncertainty` (LOW/MEDIUM/HIGH), `wouldChangeMyMind` |
| `Recommendation` | `action`, `relatedHypothesis`, `risk` (LOW/MEDIUM/HIGH) |
| `TraceEntry` | `seq`, `type` (MODEL_CALL/TOOL_CALL/POLICY_REJECTION/VALIDATION), `tool?`, `decision?`, `evidenceId?`, `durationMs`, `inputTokens?`, `outputTokens?`, `error?` |
| `Review` | `decision`, `reviewer`, `notes`, `reviewedAt` |

`category` enum (used for evaluation scoring): `SLOW_PROCESSING, CONSUMER_IMBALANCE, POD_INSTABILITY, DOWNSTREAM_LATENCY, DB_POOL_EXHAUSTION, DEPLOYMENT_REGRESSION, TLS_FAILURE, OTHER`.

## State machine

```
QUEUED ──► RUNNING ──► COMPLETED   (report valid; outcome set)
                  ├──► PARTIAL     (budget/time exhausted or tool failures, but a valid report exists)
                  └──► FAILED      (no valid report: model unavailable, malformed output after retry, internal error)
```

Transitions are enforced in `Investigation.transitionTo()`. Any other transition throws an exception, and unit tests cover every allowed and every forbidden transition. Review state is **separate** (`PENDING → ACCEPTED | REJECTED`) and allowed only from a terminal status.

## Synthetic fixture layout

```
src/main/resources/scenarios/<scenarioId>/
  scenario.json      # service, namespace, consumer group, window, narrative (no answer)
  metrics.json       # consumer lag/throughput per partition, per minute
  logs.jsonl         # {id, ts, level, logger, message}
  pods.json          # pod status, restarts, cpu/mem
evaluation/datasets/<split>/<scenarioId>/label.json   # expected category, expected tools, must-not-claim list
```

Labels live **outside** `src/main` so the running application can never read the answers.

## Synthetic Kafka event schema (stretch)

`{ eventId, schemaVersion, correlationId, occurredAt, eventType, payload }`. Schema evolution is additive only. Consumers ignore unknown fields, and `schemaVersion` changes when a field is removed or its meaning changes.

## Runbook chunks (M4)

`{ chunkId, sourceId (file path), title, section, text, embedding (vector(384)), metadata{service, category} }`, held in the pgvector table managed by Spring AI's `PgVectorStore`.
