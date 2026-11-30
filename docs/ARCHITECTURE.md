# Architecture

Status: **Proposed.** Decisions are recorded in `docs/adr/`.

## 1. Style

A **modular monolith**: one Spring Boot application with package-level module boundaries (ADR-0001). The only separately deployed process in the MVP is **one MCP server** (M3), because the protocol exercise needs a real client/server boundary. We don't run one service per technology.

## 2. Context

```
 Engineer / curl / HTTP client
          │  REST (JSON)
          ▼
┌──────────────────────── ai-investigation-service (Spring Boot 4.2) ─────────────────────────┐
│                                                                                              │
│  api ──► investigation (lifecycle, store) ──► agent (bounded orchestrator)                   │
│                                                   │            │              │              │
│                                                   ▼            ▼              ▼              │
│                                            model (port)   tools (registry  evidence          │
│                                            ├ FakeModel     + policy)       (ledger +         │
│                                            ├ Anthropic      ├ local fixture  validator)      │
│                                            └ Bedrock(M5)    └ MCP client ─────┐              │
│                                                                ▲              │              │
│  report (schema validation, reference check) ◄─────────────────┘              │              │
│  audit (trace of model/tool calls)          retrieval (M4: pgvector)          │              │
└───────────────────────────────────────────────────────────────────────────────┼──────────────┘
                                                                                │ MCP (Streamable HTTP)
                                                                     ┌──────────▼───────────┐
                                                                     │ diagnostics-mcp-server│  (M3)
                                                                     │ read-only tools over  │
                                                                     │ synthetic fixtures    │
                                                                     └───────────────────────┘
```

## 3. Modules (Java packages under `dev.incidentplatform`)

| Package | Responsibility | Depends on |
|---|---|---|
| `api` | Controllers, request/response DTOs, `@ControllerAdvice` errors, correlation-ID filter | `investigation` |
| `investigation` | `Investigation` aggregate, state machine, `InvestigationStore` (in-memory), async executor | `agent` |
| `agent` | `InvestigationOrchestrator`: the bounded loop, budgets, stop conditions, prompt assembly | `model`, `tools`, `evidence`, `report`, `audit` |
| `model` | `ModelGateway` port. `FakeModelGateway` (scripted, deterministic) and `SpringAiModelGateway` (adapter over Spring AI `ChatModel`) | Spring AI only in the adapter |
| `tools` | `DiagnosticTool` interface, `ToolRegistry`, `ToolPolicy` (allowlist, argument schema, scope, timeout) | `evidence` |
| `evidence` | `EvidenceLedger` (assigns `EV-n` IDs, stores sanitized payloads), `Sanitizer` (redaction, size caps) | — |
| `report` | Report schema, `ReportValidator` (JSON schema + evidence-reference integrity) | `evidence` |
| `audit` | `TraceRecorder`: model/tool spans with timing and tokens | — |
| `fixtures` | Loads synthetic scenarios from `classpath:scenarios/<id>/` | — |
| `retrieval` (M4) | Runbook ingestion, chunking, `RunbookSearch` over the Spring AI `VectorStore` | Spring AI |

**Dependency rule:** `agent` depends on *interfaces* (`ModelGateway`, `DiagnosticTool`). Spring AI types never leak out of `model` or `retrieval`. That keeps the provider abstraction thin and the core loop testable with no network. We check this rule in review; ArchUnit is optional.

## 4. Request flow (M1–M2)

1. `POST /api/v1/investigations` → validate the request → create the `Investigation(QUEUED)` → submit it to a bounded executor → return 202.
2. The worker sets the status to `RUNNING`, creates an `EvidenceLedger` and a `Budget` (steps, tokens, wall-clock).
3. Loop: `ModelGateway.next(conversation, toolSpecs)` returns either `ToolCallRequests` or a `FinalAnswer`.
   - Each requested tool call goes through `ToolPolicy.authorize(call, scope)`, then executes with a timeout. Its result is sanitized, then recorded as `EV-n`. Rejected calls go back to the model as error results, and they count against the budget.
   - The budget is checked after every step.
4. Final answer → `ReportValidator`: schema check, then **every `evidenceId` must exist in the ledger**. Invalid references are dropped and recorded. A hypothesis left with zero references is removed. If none remain, the outcome is `INSUFFICIENT_EVIDENCE`.
5. The status becomes `COMPLETED`, or `PARTIAL` (budget exhausted, or some tools failed but a report exists), or `FAILED` (no usable report). The trace is stored.
6. `POST /review` records the reviewer's decision. **Nothing is executed.**

## 5. Key design choices (summary; full reasoning in ADRs)

| Decision | Choice | ADR |
|---|---|---|
| Deployment shape | Modular monolith + 1 MCP server | 0001 |
| First model provider | Anthropic API via Spring AI (Bedrock second, M5), **pending owner choice** | 0002 |
| Agent loop ownership | **Our code** owns the loop. The framework is used only for model I/O and tool schemas. | 0003 |
| Persistence | In-memory `ConcurrentHashMap` behind an interface. Postgres in M6. | 0004 |
| Embeddings / vector store | Local ONNX embeddings + pgvector (M4) | 0005 |

## 6. Alternatives considered

- **Spring AI's built-in tool loop (`ToolCallAdvisor`):** less code, but budgets, per-call authorization and evidence IDs would live inside framework callbacks, and you would learn less about agent mechanics. Rejected for the core loop. We may still use it in a comparison spike.
- **LangGraph (Python) orchestrator:** explicit graph state is attractive, but it adds a second language to the critical path. Kept as a separate experiment in `experiments/`.
- **Anthropic Managed Agents:** hosted loop and sandbox. It removes the very loop the owner wants to learn, and the platform must enforce read-only access locally. Not used.
- **Microservices per tool domain:** premature. Operational cost with no learning benefit at this stage.

## 7. Cross-cutting concerns

- **Correlation:** an `X-Correlation-Id` header (generated if absent) goes into the MDC and is echoed in responses and traces.
- **Timeouts:** per tool call (default 2 s), per model call (default 60 s), per investigation (default 120 s). All are configurable.
- **Concurrency:** a virtual-thread executor capped by a semaphore (default 4). New submissions get a 429 when the queue (default 20) is full.
- **Configuration:** `application.yaml` plus environment variables. Secrets come **only** from the environment (`ANTHROPIC_API_KEY`).
