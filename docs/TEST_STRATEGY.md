# Test Strategy (proposed)

**Principle:** every automated test is deterministic and needs no credentials. Live-model tests are opt-in via a Maven profile (`-Plive`) and an environment key. Their results go into `EVALUATION.md`, not into the pass/fail of the build.

| Layer | Scope | Tools | Examples |
|---|---|---|---|
| Unit | Pure logic | JUnit 6, AssertJ, Mockito | request validation; state transitions (all allowed + forbidden); `ToolPolicy` scope/schema; `Budget`; `ReportValidator` reference integrity; `Sanitizer` redaction |
| Slice | Web layer | `@WebMvcTest` | 400 shapes, 404, 409, 202 + Location, correlation ID echo |
| Integration | Full Spring context + `FakeModelGateway` | `@SpringBootTest`, Awaitility | submit → poll → COMPLETED report for `lag-slow-consumer-01` |
| Contract (adapter) | `SpringAiModelGateway` request shape | captured request / recorded response JSON | no `temperature` sent; tool schemas emitted with `additionalProperties:false` (R3/R4) |
| Integration (M3+) | MCP client ↔ server | in-process server on a random port | tool discovery lists exactly the allowlisted tools; unauthenticated call rejected |
| Integration (M4+) | pgvector retrieval | Testcontainers 2 (`testcontainers-postgresql`) | ingest 3 runbooks; known query returns the expected chunk ID |
| E2E scenarios | Behaviour under failure | fake model scripts | known incident; ambiguous → abstain; provider timeout → retry → FAILED; malformed JSON → repair → OK/FAILED; injection; unauthorized tool |
| Live (opt-in) | Real provider | `-Plive` | 1 smoke run; evaluation runs (M5) |

## M1 acceptance tests (must pass before M1 is closed)

1. `POST` a valid request → 202, ID prefix `inv_`, status QUEUED.
2. `POST` an invalid window (end ≤ start) → 400 with a field error on `windowEnd`.
3. `GET` an unknown ID → 404 Problem Details.
4. With the fake model scripted for `lag-slow-consumer-01`: within 5 s the status is `COMPLETED`, the hypothesis category is `SLOW_PROCESSING` and every cited evidence ID exists.
5. Fake model cites `EV-9` (non-existent) → the reference is removed, `validationIssues` has `UNKNOWN_EVIDENCE_REF`, and a hypothesis with no remaining refs is removed.
6. Fake model requests `get_consumer_metrics` for an out-of-scope consumer group → the policy rejects it, the trace has `POLICY_REJECTION`, and the tool is not executed.
7. Fake model never finishes → after 8 steps the status is `PARTIAL` with failure `BUDGET_EXHAUSTED`.
8. `POST /review` before terminal → 409. After terminal → 200. A second review → 409.
9. The live smoke test (`-Plive`, manual) produces a schema-valid report. The owner records tokens and latency.

## CI (M6, proposed GitHub Actions)

`mvn -B verify` on JDK 21, gitleaks secret scan and Surefire report upload. No live tests in CI.
