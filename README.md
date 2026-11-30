# agentic-ai-incident-platform

An AI-native service that investigates synthetic distributed-system incidents (Kafka lag, pod restarts, pool exhaustion and more). A model chooses from **read-only** diagnostic tools, gathers evidence and returns ranked, evidence-cited root-cause hypotheses. A **human** then reviews them. Nothing is ever executed automatically.

> **Status: M0, planning.** No application code yet. The architecture and versions are awaiting owner approval. See [`docs/IMPLEMENTATION_PLAN.md`](docs/IMPLEMENTATION_PLAN.md).

## Documentation

| Doc | Purpose |
|---|---|
| [PRD](docs/PRD.md) | Scope, requirements, gaps found |
| [Architecture](docs/ARCHITECTURE.md) | Modules, flow, alternatives |
| [Tech stack](docs/TECH_STACK.md) | Verified versions, compatibility risks, cost and resource estimates |
| [API](docs/API_SPECIFICATION.md) / [Data model](docs/DATA_MODEL.md) | Contracts |
| [Agent design](docs/AI_AGENT_DESIGN.md) | Bounded loop, tools, prompts, RAG |
| [Security](docs/SECURITY.md) / [Tests](docs/TEST_STRATEGY.md) / [Evaluation](docs/EVALUATION.md) | Controls and measurement |
| [ADRs](docs/adr/) / [Learning log](docs/LEARNING_LOG.md) | Decisions and progress |

## Planned stack

Java 21 · Spring Boot 4.2.0 · Spring AI 2.1.0 · MCP Java SDK 2.2.0 · Anthropic API (Bedrock later) · pgvector · Testcontainers 2.

## Limitations

Synthetic data only. Localhost only. Not production software. Live model calls cost money and are opt-in.
