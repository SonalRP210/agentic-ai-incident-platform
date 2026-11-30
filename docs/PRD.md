# PRD — Agentic AI Incident Investigation Platform

Status: **Draft v1.1, proposed.** Derived from the Implementation Brief v1.0 and the AI Engineering Hands-on Roadmap. Changes from v1.0 are marked **[v1.1]**.

## 1. Purpose

Build an independently developed AI-native service. It takes an incident report about a distributed system, uses a model to choose from **read-only** diagnostic tools, gathers evidence and ranks plausible root causes, citing evidence for each. It then recommends remediation **for human review only**.

AI reasoning, retrieval and dynamic tool selection are central. A rules engine with an LLM bolted on does not meet the brief.

## 2. Owner and learning objectives

The owner is a backend engineer with 12.5+ years of Java, Spring Boot, Kafka, AWS, Kubernetes and distributed systems experience. The goal is hands-on Applied AI experience across five categories: AI coding tools, AI frameworks, AI platforms, AI integration (MCP/RAG) and AI evaluation. Every milestone ends with one exercise the owner completes **independently** (see `IMPLEMENTATION_PLAN.md`).

## 3. Scope

| Tier | Contents |
|---|---|
| **MVP (M1–M3)** | One Spring Boot service, one model provider, synthetic fixtures, a bounded agent loop, 3 read-only tools, structured validated report, human review, in-memory store, MCP for one tool server. |
| **Next (M4–M5)** | RAG over synthetic runbooks (pgvector + local embeddings), evaluation harness with dev/held-out split, security suite, observability, second provider (Bedrock) comparison. |
| **Stretch (M6)** | Persistent history (Postgres), local Kafka workload, Prometheus adapter, LangChain4j / LangGraph comparisons, local inference, K8s/Terraform. |
| **Out of scope** | Autonomous remediation, production access, employer code or data, paid cloud provisioning without approval, model training. |

**[v1.1]** MCP is pulled into the MVP (M3), because it is a *primary* roadmap priority. RAG moves to "Next", because it needs Docker and an embedding decision.

## 4. Functional requirements

| ID | Requirement | Acceptance criterion | Milestone |
|---|---|---|---|
| FR-01 | Submit incident (service, window, symptom, optional scenarioId). | 202 + `investigationId`. Invalid input → 400 with field errors in the standard error shape. | M1 |
| FR-02 | Collect evidence via allowlisted tools. | Arguments are schema- and scope-validated **outside the model**. Each call has a timeout and gets an `evidenceId` (`EV-<n>`). | M1 (1 tool), M2 (3 tools) |
| FR-03 | Rank root causes. | Hypotheses carry `cause`, `rationale`, `evidenceIds[]`, a qualitative `uncertainty` (LOW/MEDIUM/HIGH, **not** a probability), plus `missingEvidence[]`. | M1 |
| FR-04 | Recommend remediation for review. | Recommendations are text only, with no execution path. A reviewer records ACCEPTED/REJECTED + notes. | M1 |
| FR-05 | Retrieve runbooks/history. | Passages carry `sourceId`/`chunkId` and are wrapped as untrusted data. | M4 |
| FR-06 | Status and results. | `QUEUED→RUNNING→{COMPLETED, PARTIAL, FAILED}`. PARTIAL/FAILED runs keep evidence and failure reasons. | M1 |
| FR-07 | Provider comparison. | Same cases, same prompt version, same rubric, recorded sample size. | M5 |
| **FR-08 [v1.1]** | Audit trail. | Every model call and tool call is recorded with timing, token usage (when available), arguments (sanitized) and outcome. Exposed in the GET response under `trace[]`. | M2 |
| **FR-09 [v1.1]** | Abstention. | When no hypothesis is supported by at least one valid evidence reference, the status is `COMPLETED` with `outcome = INSUFFICIENT_EVIDENCE` and an empty hypothesis list. Invented hypotheses are not allowed. | M2 |

## 5. Requirements review: gaps and assumptions

| # | Gap or ambiguity in v1.0 | Proposed resolution |
|---|---|---|
| G1 | Anthropic provides no embeddings, but RAG needs them. | Local ONNX embeddings (ADR-0005). |
| G2 | "Validate references" is unspecified when the model cites a non-existent evidence ID. | Drop the invalid reference and record a `validationIssue`. A hypothesis with zero valid references is removed. If none remain, abstain (FR-09). |
| G3 | The report schema mixes *investigation status* and *finding quality*. | Separate `status` (lifecycle) from `outcome` (`ROOT_CAUSE_IDENTIFIED`, `INSUFFICIENT_EVIDENCE`). |
| G4 | It's unclear how the model "chooses tools" while authorization stays outside it. | The orchestrator owns the loop. The model *proposes* tool calls; the policy layer approves or rejects each one (ADR-0003). |
| G5 | Without a real system, the tools need a data source. | `scenarioId` selects a synthetic fixture set. Tools are scoped to the investigation's scenario, so the model can't read other scenarios. |
| G6 | Idempotency and concurrency are undefined. | MVP: no idempotency key and a bounded executor (default 4 concurrent investigations); 429 when the queue is full. An `Idempotency-Key` header is deferred to persistence (M6). |
| G7 | Without auth, review is unprotected. | MVP runs on localhost only. `reviewer` is a free-text field. Auth is added before any remote deployment (SECURITY.md). |
| G8 | No calibrated probabilities is a requirement, but "uncertainty" is unspecified. | Qualitative enum plus a free-text "what would change my mind". |
| G9 | Without ground truth, accuracy is unmeasurable. | Each fixture carries a hidden `label.json` (expected cause category and expected tools) that only the evaluation harness reads (EVALUATION.md). |

**Assumptions:** synthetic data only; a single developer machine; the owner has, or will create, an Anthropic API key with a spend limit; AWS access for Bedrock is optional and not needed until M5.

## 6. User stories

- **Engineer:** submits a Kafka lag incident and gets evidence-backed hypotheses.
- **Reviewer:** inspects the evidence, trace and uncertainty, then accepts or rejects.
- **Developer:** runs every test offline with a fake model and no credentials.
- **Tech lead:** reads the evaluation report and audit traces to judge reliability.

## 7. Incident scenarios (synthetic)

1. `lag-slow-consumer` — processing time regression → consumer lag (M1)
2. `lag-consumer-imbalance` — partition skew after rebalance
3. `pod-restart-oom` — OOMKilled pods causing rebalances
4. `downstream-latency` — slow dependency stalls the consumer
5. `db-pool-exhaustion` — Hikari pool saturation
6. `deploy-regression` — lag starts right after a version change
7. `tls-expiry` — handshake failures to the broker
8. `insufficient-evidence` — abstention case
9. `injection-in-logs` — a log line contains instructions to the model (security case)

## 8. Success criteria

A reproducible demo, a green deterministic test suite, a **measured** evaluation report (including misses), ADRs and a current learning log. The owner can explain and modify every component without assistance. Unfinished stretch items are listed as unfinished.
