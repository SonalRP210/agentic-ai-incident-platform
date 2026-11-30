# Learning Log

One entry per milestone, or per significant experiment. Record what *actually* happened, including rejected AI suggestions.

---

### 2026-11-30 / M0 — Planning

- **Concept learned:** _(owner fills in)_
- **What I implemented or changed:** Reviewed the AI-generated planning docs: PRD v1.1, architecture, contracts, ADRs 0001–0005.
- **AI tool used and how:** Claude Code read the brief + roadmap, checked versions against Maven Central POMs and Docker Hub, and drafted docs.
- **Decision / alternative considered:** _(owner: record your answers to D1–D7 in IMPLEMENTATION_PLAN.md)_
- **Test or measurement (actual output):** No code yet. Version checks: Spring Boot 4.2.0, Spring AI 2.1.0 (built against Boot 4.2.0), MCP SDK 2.2.0.
- **Failure, limitation or rejected suggestion:** _(owner)_
- **What I can now explain independently:** _(owner)_
- **Next experiment:** M1 spike R2. How does Spring AI 2.1 return tool-call requests without executing them?

---

### 2026-11-30 / M1 — Investigation core (AI-generated, awaiting owner review)

- **Concept learned:** Tool calling vs. orchestration. The model only *requests* a tool call, and our loop decides whether it runs. In Spring AI 2.1 the `ChatModel` never executes tools; ChatClient's `ToolCallAdvisor` does. Calling `ChatModel` directly therefore gives you the control the brief requires.
- **What was implemented:** REST API + Problem Details, state machine, in-memory store, bounded executor (429), `ModelGateway` port, `FakeModelGateway`, `SpringAiModelGateway`, `EvidenceLedger`, `ReportValidator`, `ToolPolicy`, `get_consumer_metrics`, the bounded loop (steps/tokens/time), trace, the `lag-slow-consumer-01` fixture.
- **AI tool used and how:** Claude Code wrote the code from the approved plan. It used `javap` on the real Spring AI 2.1.0 jars instead of tutorials, which found that the 1.x `internalToolExecutionEnabled` option no longer exists.
- **Decision / alternative considered:** JSON Schema library vs. Bean Validation for the report. Chose Bean Validation on typed records (fewer dependencies). Tool argument checks are hand-written per tool and mirror the schema sent to the model.
- **Test or measurement (actual output):** `mvn -B verify` reports `Tests run: 53, Failures: 0, Errors: 0, Skipped: 2`. Skipped = owner exercise. Demo via curl: COMPLETED, 2 model calls, 1 tool call, 117 ms (fake model). **No live model run yet.**
- **Failure, limitation or rejected suggestion:** The first full run failed: `validRequestIsAccepted expected QUEUED but was RUNNING`. It was a real race. `submit()` took its snapshot after handing work to the executor, so a fast worker had already started. Fix: snapshot before `execute()`, then 3 consecutive green runs. Known limitations: no retries/repair turn yet (M2); the sanitizer isn't built yet (M2); state is lost on restart.
- **What I can now explain independently:** _(owner)_
- **Next experiment:** _(owner)_ Run `mvn -B verify -Plive` once and record tokens, latency, and whether the model chose the tool and cited EV-1.

---

### Template

```
Date / milestone:
Concept learned:
What I implemented or changed:
AI tool used and how:
Decision / alternative considered:
Test or measurement (actual output):
Failure, limitation or rejected suggestion:
What I can now explain independently:
Next experiment:
```
