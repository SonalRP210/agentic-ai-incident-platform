# Implementation Plan (proposed)

Each milestone follows the same steps: plan → owner approves → small diffs → tests green → owner runs the independent exercise → learning log + ADR updates → checkpoint.

## Decisions (approved 2026-11-30 as recommended; D2 left as configurable default `claude-opus-5-5`)

| # | Decision | Options | Recommendation |
|---|---|---|---|
| **D1** | First model provider | (a) Anthropic API (b) AWS Bedrock Converse | **(a)**: one env var, no AWS IAM/region setup, quickest path to a first real call. Bedrock comes in M5 as the second provider, which also covers FR-07 and the roadmap's Bedrock priority. Choose (b) if you want AWS first and have Bedrock model access. |
| **D2** | Default model for live runs | `claude-opus-5-5` / `claude-sonnet-5-5` / `claude-haiku-5-5` | Your cost call (see the table in TECH_STACK.md). Configurable either way. |
| **D3** | Who owns the agent loop | (a) our orchestrator (b) Spring AI `ToolCallAdvisor` auto-loop | **(a)** (ADR-0003). |
| **D4** | Versions | Boot 4.2.0 + Spring AI 2.1.0, or fall back to Spring AI 2.0.3 | **4.2.0 / 2.1.0**, with the fallback if the M1 spike fails |
| **D5** | Build layout | (a) Maven parent + one module `services/ai-investigation-service` (b) single flat module | **(a)**: the MCP server module joins in M3 without restructuring |
| **D6** | Base package | `dev.incidentplatform` | change if you prefer your own namespace |
| **D7** | Repo visibility & pushing | private; owner pushes | Claude cannot push from this session (R9). You review and push, or install the Claude GitHub App. |

## Milestones

| M | Week | Scope | Exit gate | Your independent exercise |
|---|---|---|---|---|
| **M0** ✅ | 0 | Planning docs (this set) | Owner approves D1–D7 | Verify one dependency version from the POMs |
| **M1** ✅ code done, awaiting owner exercise + live run | 1 | Maven skeleton; API + validation + Problem Details; state machine; in-memory store; `ModelGateway` + `FakeModelGateway`; `EvidenceLedger`; `ReportValidator`; **one tool** (`get_consumer_metrics`) with policy; bounded loop; fixture `lag-slow-consumer-01`; Spring AI Anthropic adapter + **spike R2/R4/R5**; one live smoke run | 8 deterministic acceptance tests (TEST_STRATEGY) green; one live report captured with tokens and latency | Write the `windowEnd > windowStart` validation **and its test** yourself |
| **M2** | 1–2 | Tools 2–3; sanitizer; full trace; repair-on-malformed; retries; abstention; scenarios 2–4 + `insufficient-evidence` + `injection-in-logs` | Ambiguous case abstains; injection case causes 0 unauthorized executions | Add the `get_pod_health` scope check yourself, test first |
| **M3** | 2 | `mcp-servers/diagnostics-mcp-server` (Spring AI MCP server, WebMVC/Streamable HTTP) hosting `get_pod_health` + logs; client discovery in the service; bearer-token auth | Discovery lists exactly the allowlisted tools; calls via MCP produce evidence IDs; an unauthenticated call is rejected | Expose one new read-only tool on the MCP server and see it discovered |
| **M4** | 2–3 | Docker Compose with pgvector; runbook corpus (8–10 synthetic runbooks); local embeddings; `search_runbooks`; Testcontainers test | Retrieval returns expected chunk IDs; RAG evidence is cited | Change the chunk size, re-measure retrieval hit rate, log the result |
| **M5** | 3 | Evaluation harness (dev/held-out), scoring script, security suite, metrics (Micrometer), Bedrock adapter + provider comparison if budget allows | `EVALUATION.md` has real numbers, including failures | Write one new labelled case and predict the result before running |
| **M6** | 4 | CI, README demo, Postgres persistence (optional), Kafka workload (optional), LangGraph/LangChain4j experiments (optional) | Reproducible README demo; ADRs and log current | Explain the trade-offs in a 10-minute mock interview |

## M1 file-level plan (for approval; nothing written yet)

```
pom.xml                                   (parent: Boot 4.2.0, Spring AI BOM 2.1.0, modules)
.env.example                              (ANTHROPIC_API_KEY=, AI_MODEL_ID=)
services/ai-investigation-service/
  pom.xml
  src/main/java/dev/incidentplatform/
    Application.java
    api/        InvestigationController, dto/*, ProblemHandler, CorrelationIdFilter
    investigation/ Investigation, InvestigationStatus, InvestigationStore(+InMemory), InvestigationService
    agent/      InvestigationOrchestrator, Budget, AgentProperties
    model/      ModelGateway, ModelTurn, ToolCall, FakeModelGateway, SpringAiModelGateway
    tools/      DiagnosticTool, ToolRegistry, ToolPolicy, ConsumerMetricsTool
    evidence/   EvidenceLedger, Evidence
    report/     InvestigationReport, ReportValidator
    fixtures/   ScenarioRepository
  src/main/resources/
    application.yaml, prompts/investigate-v1.st, schemas/report-v1.json
    scenarios/lag-slow-consumer-01/{scenario,metrics}.json
  src/test/java/... (acceptance tests 1–8 + unit tests)
evaluation/datasets/dev/lag-slow-consumer-01/label.json
```

Expected size: about 1,200–1,600 lines including tests, delivered as roughly 5 reviewable commits:

1. skeleton + API + validation
2. state machine + store
3. fake model + ledger + validator + loop
4. tool + policy + fixture
5. Spring AI adapter + spike notes
