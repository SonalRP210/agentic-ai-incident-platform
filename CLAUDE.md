# CLAUDE.md

Guidance for AI coding assistants working in this repository.

## Roles
The owner is the technical lead. The assistant is an engineering assistant and mentor. The owner's learning is a primary goal: explain new concepts and design decisions, and give one independent exercise per milestone.

## Hard rules
- Implement **one approved milestone at a time** (`docs/IMPLEMENTATION_PLAN.md`). Show the plan before code and the diff after.
- Synthetic data only. No employer code, data, hostnames or names.
- Tools are **read-only**. Never add shell, SQL, URL-fetch or mutating tools. Authorization is enforced in code, never by the model.
- Automated tests use `FakeModelGateway` and need no credentials. Live calls are only allowed behind `-Plive`.
- Do not set `temperature`/`top_p`/`top_k` or forced `tool_choice` on Claude requests (see TECH_STACK R3/R4).
- Do not override versions managed by the Spring Boot parent or the Spring AI BOM.
- Never commit secrets. Credentials come only from environment variables.
- Do not push, publish, or provision paid resources without explicit owner approval.
- Record actual test output and metrics, including failures. Never invent results.

## Conventions
- Base package `dev.incidentplatform`. Spring AI types stay inside the `model` and `retrieval` adapters.
- Jackson 3 (`tools.jackson.*`), JUnit 6, AssertJ.
- Update ADRs when a decision changes, and add a `docs/LEARNING_LOG.md` entry per milestone.

## Commands (from M1)
- `mvn -B verify`: all deterministic tests
- `mvn -B verify -Plive`: includes the opt-in live smoke test (requires `ANTHROPIC_API_KEY`)
