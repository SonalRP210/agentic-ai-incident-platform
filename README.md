# agentic-ai-incident-platform

An AI-native service that investigates synthetic distributed-system incidents (Kafka lag, pod restarts, pool exhaustion and more). A model chooses from **read-only** diagnostic tools, gathers evidence and returns ranked, evidence-cited root-cause hypotheses. A **human** then reviews them. Nothing is ever executed automatically.

> **Status: M1, investigation core.** One read-only tool, a bounded agent loop, a validated report and human review. See [`docs/IMPLEMENTATION_PLAN.md`](docs/IMPLEMENTATION_PLAN.md).

## Run it

Requires JDK 21 and Maven 3.9+. No Docker, and no API key for the default fake model.

```bash
mvn -B verify                                   # deterministic tests, no network
mvn -B -DskipTests install
java -jar services/ai-investigation-service/target/ai-investigation-service-0.1.0-SNAPSHOT.jar
```

```bash
curl -s -X POST localhost:8080/api/v1/investigations -H 'Content-Type: application/json' -d '{
  "service":"event-consumer","symptom":"Kafka consumer lag increased",
  "windowStart":"2026-12-01T10:00:00Z","windowEnd":"2026-12-01T10:30:00Z",
  "scenarioId":"lag-slow-consumer-01"}'
curl -s localhost:8080/api/v1/investigations/<investigationId>
curl -s -X POST localhost:8080/api/v1/investigations/<investigationId>/review \
  -H 'Content-Type: application/json' -d '{"decision":"ACCEPTED","reviewer":"me"}'
```

**With a real model** (costs money, so set a spend limit first): `export ANTHROPIC_API_KEY=...`, then either
`SPRING_PROFILES_ACTIVE=anthropic java -jar …` or `mvn -B verify -Plive` (writes `target/live-smoke.json`).
The model is `claude-opus-5-5` by default; override it with `AI_MODEL_ID`.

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
