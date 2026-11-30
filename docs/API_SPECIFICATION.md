# API Specification — v1 (proposed)

Base path `/api/v1`. JSON only (`application/json`). An OpenAPI document will be generated from the code by springdoc and checked against this spec. **This spec is the contract. Code must follow it, not the other way round.**

## Common

- Request header `X-Correlation-Id` (optional). It is echoed on every response and generated if absent.
- Timestamps are ISO-8601 UTC (`Instant`).
- Error shape (RFC 9457 Problem Details, the Spring `ProblemDetail` default):

```json
{
  "type": "https://incident-platform.local/problems/validation",
  "title": "Invalid request",
  "status": 400,
  "detail": "windowEnd must be after windowStart",
  "correlationId": "c0ffee-…",
  "errors": [{ "field": "windowEnd", "message": "must be after windowStart" }]
}
```

## POST /investigations

Request:

```json
{
  "service": "event-consumer",
  "symptom": "Kafka consumer lag increased",
  "windowStart": "2026-12-01T10:00:00Z",
  "windowEnd": "2026-12-01T10:30:00Z",
  "scenarioId": "lag-slow-consumer-01"
}
```

Validation:

| Field | Rule |
|---|---|
| `service` | required, `^[a-z0-9-]{1,63}$` |
| `symptom` | required, 1–500 chars |
| `windowStart`, `windowEnd` | required; end after start; window ≤ 6 h |
| `scenarioId` | required in MVP (selects the fixtures), `^[a-z0-9-]{1,64}$`; must exist, otherwise 400 |

Responses:

- `202 Accepted` with a `Location: /api/v1/investigations/{id}` header and the body `{ "investigationId": "inv_…", "status": "QUEUED" }`
- `400` validation error
- `429` executor queue full (with `Retry-After`)

## GET /investigations/{id}

`200` response:

```json
{
  "investigationId": "inv_06613390b97148f480683a8d36a056db",
  "correlationId": "demo-123",
  "status": "COMPLETED",
  "outcome": "ROOT_CAUSE_IDENTIFIED",
  "request": { "...": "echo of the submitted request" },
  "hypotheses": [
    {
      "rank": 1,
      "cause": "Consumer processing time regressed from ~40 ms to ~900 ms per record",
      "category": "SLOW_PROCESSING",
      "rationale": "Lag grows linearly on all partitions while ingress rate is flat (EV-1); logs show per-record latency warnings starting 10:04 (EV-2).",
      "evidenceIds": ["EV-1", "EV-2"],
      "uncertainty": "MEDIUM",
      "wouldChangeMyMind": "Pod restarts or rebalances in the same window"
    }
  ],
  "recommendations": [
    { "action": "Compare processing latency before/after the 10:04 change; consider scaling consumers within partition count", "relatedHypothesis": 1, "risk": "LOW" }
  ],
  "missingEvidence": ["Deployment history for event-consumer"],
  "evidence": [
    { "id": "EV-1", "tool": "get_consumer_metrics", "source": "fixture:lag-slow-consumer-01/metrics.json", "collectedAt": "…", "summary": "…", "payload": "{…tool data as JSON text, ≤ 8 KB…}", "truncated": false }
  ],
  "validationIssues": [ { "code": "UNKNOWN_EVIDENCE_REF", "detail": "EV-9 cited by hypothesis 2; removed" } ],
  "review": { "status": "PENDING" },
  "model": { "provider": "anthropic", "modelId": "…", "promptVersion": "investigate-v1" },
  "usage": { "modelCalls": 4, "toolCalls": 3, "inputTokens": 21000, "outputTokens": 2400, "durationMs": 18450 },
  "failure": null,
  "trace": [ { "seq": 1, "type": "MODEL_CALL", "durationMs": 3100, "inputTokens": 4000, "outputTokens": 300 }, { "seq": 2, "type": "TOOL_CALL", "tool": "get_consumer_metrics", "decision": "ALLOWED", "evidenceId": "EV-1", "durationMs": 12 } ],
  "createdAt": "…", "updatedAt": "…"
}
```

- `status ∈ {QUEUED, RUNNING, COMPLETED, PARTIAL, FAILED}`
- `outcome ∈ {ROOT_CAUSE_IDENTIFIED, INSUFFICIENT_EVIDENCE, null}` (`null` until the run is terminal)
- `failure` (when FAILED or PARTIAL): `{ "code": "BUDGET_EXHAUSTED" | "MODEL_UNAVAILABLE" | "MALFORMED_OUTPUT" | "TIMEOUT" | "INTERNAL", "detail": "…" }`
- `404` for an unknown ID.

## POST /investigations/{id}/review

```json
{ "decision": "ACCEPTED", "reviewer": "sonal", "notes": "Matches the latency graph" }
```

- `decision ∈ {ACCEPTED, REJECTED}`, `notes` ≤ 2000 chars
- `200` returns the review object.
- `404` unknown ID. `409` if the investigation is not terminal or has already been reviewed (the first review wins; reviews are immutable in the MVP).
- **This endpoint never triggers execution of any recommendation.**

## GET /actuator/health

Spring Boot Actuator. Only `health` and `info` are exposed, with `show-details: never`.
