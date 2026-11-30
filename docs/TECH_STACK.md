# Tech Stack & Dependency Compatibility

Status: **Proposed — awaiting owner approval.** Verified 2026-11-30.

## How versions were verified

Versions come from primary sources, not from memory:

1. **Released versions**: `maven-metadata.xml` on Maven Central (`repo1.maven.org`) and Docker Hub tag listings.
2. **Compatibility**: the *published POMs* of the artifacts themselves. A POM shows exactly which versions a library was compiled and tested against. That is stronger evidence than a docs page, which can lag behind.
3. **Managed versions**: `spring-boot-dependencies-4.2.0.pom`, which pins the transitive libraries (Kafka, Testcontainers, Jackson, JUnit and more).

To re-run the checks yourself (an independent exercise, see the end of this file):

```bash
curl -s https://repo1.maven.org/maven2/org/springframework/ai/spring-ai-autoconfigure-model-anthropic/2.1.0/spring-ai-autoconfigure-model-anthropic-2.1.0.pom | grep -A1 spring-boot-autoconfigure
```

## Proposed pinned versions

| Component | Version | Evidence | Phase |
|---|---|---|---|
| Java (OpenJDK) | 21 LTS (21.0.13 installed) | `java -version` | M1 |
| Maven | 3.9.11 | `mvn -v` | M1 |
| Spring Boot | **4.2.0** (released 2026-11-19) | Maven Central latest release | M1 |
| Spring Framework | 7.1.0 | managed by Boot 4.2.0 | M1 |
| Spring AI BOM | **2.1.0** (released 2026-11-19) | Maven Central latest release | M1 |
| Spring AI ↔ Boot | 2.1.0 is compiled against Boot **4.2.0** | `spring-ai-autoconfigure-model-anthropic-2.1.0.pom` | M1 |
| Anthropic Java SDK | 3.8.0 (transitive, **do not override**) | `spring-ai-anthropic-2.1.0.pom` (latest standalone is 3.14.0) | M1 |
| Jackson | 3.1.8 (**Jackson 3**: `tools.jackson.*` packages) | Boot 4.2.0 dependencies POM | M1 |
| JUnit Jupiter | 6.1.3 | Boot 4.2.0 dependencies POM | M1 |
| Mockito | 5.24.0 | Boot 4.2.0 dependencies POM | M1 |
| Micrometer / Tracing | 1.18.0 / 1.8.0 | Boot 4.2.0 dependencies POM | M1 / M4 |
| networknt json-schema-validator | 3.0.9 | Maven Central | **Not used in M1.** Report structure is checked with Jakarta Bean Validation on typed records, which needs one fewer dependency. Revisit when tool schemas need generic validation. |
| springdoc-openapi | 3.2.1 (built against Boot 4.2.0) | `springdoc-openapi-3.2.1.pom` | M1 (optional) |
| MCP Java SDK | 2.2.0 (transitive via Spring AI 2.1.0) | `spring-ai-mcp-2.1.0.pom` | M3 |
| Spring AI MCP starters | `spring-ai-starter-mcp-client`, `spring-ai-starter-mcp-server-webmvc` | Spring AI 2.1.0 BOM | M3 |
| Spring AI pgvector | `spring-ai-starter-vector-store-pgvector` | Spring AI 2.1.0 BOM | M4 |
| Local embeddings | `spring-ai-starter-model-transformers` (ONNX, runs locally) | Spring AI 2.1.0 BOM | M4 |
| PostgreSQL JDBC | 42.7.14 | Boot 4.2.0 dependencies POM | M4 |
| pgvector image | `pgvector/pgvector:0.8.7-pg18` | Docker Hub | M4 |
| Testcontainers | 2.0.5 (**module names changed**: `testcontainers-postgresql`, `testcontainers-kafka`) | Boot 4.2.0 POM + Maven Central | M4 |
| Kafka clients / Spring Kafka | 4.4.0 / 4.2.0 | Boot 4.2.0 dependencies POM | Stretch |
| Kafka image | `apache/kafka:4.4.0` (KRaft, no ZooKeeper) | Docker Hub | Stretch |
| Bedrock (Converse) | `spring-ai-starter-model-bedrock-converse` (AWS SDK 2.55.14 transitive) | `spring-ai-bedrock-converse-2.1.0.pom` | M5 (2nd provider) |
| LangChain4j | 1.24.1 | Maven Central | Stretch experiment only |

**Rule:** we import the Spring Boot parent and the Spring AI BOM, and **do not override managed versions**. Version drift between Spring AI and its provider SDKs is the most common cause of breakage.

## Compatibility risks found during verification

These are real findings, not hypotheticals. Each one becomes a test or a spike task in M1.

| # | Finding | Impact | Mitigation |
|---|---|---|---|
| R1 | Spring AI **2.1.0 is a fresh `.0` release** (11 days old). | Possible early bugs. | Fall back to Spring AI 2.0.3 with a matching Boot 4.1.x if the M1 spike fails. Record the outcome in an ADR. |
| R2 ✅ **Resolved in M1** | The 1.x option `internalToolExecutionEnabled` **is absent** from `ToolCallingChatOptions` in 2.1.0. The 2.x jars contain `ToolCallAdvisor`, `ToolCallingAdvisor`, `ToolCallingManager` and `ToolExecutionEligibilityChecker`. | Most online tutorials (1.x) are stale for user-controlled tool loops. | **Spike result:** bytecode of `AnthropicChatModel.call()` in 2.1.0 only calls `ToolCallingManager.resolveToolDefinitions()` and never `executeToolCalls()`. Calling `ChatModel` directly returns tool calls unexecuted; execution lives in ChatClient's `ToolCallAdvisor`. We also register definition-only callbacks that throw if executed. |
| R3 | Current Claude models (Opus 5.5, Sonnet 5.5) **return HTTP 400 for forced `tool_choice`** (`any` / specific tool). | Any "force the model to call tool X" pattern fails. | Use `tool_choice: auto`, strict tool schemas and prompt steering. Produce the final report through structured output, not a forced tool. |
| R4 ✅ **Mitigated in M1** | API version `2026-10-21` **rejects `temperature`, `top_p` and `top_k`**. Opus 5.5 also rejects disabling thinking and `budget_tokens`. | Spring AI options that send a default temperature cause a 400. | `AnthropicChatProperties.Options.temperature` defaults to null. `SpringAiModelGatewayTest` asserts temperature/topP/topK are null and tool_choice is `auto` or `none`. |
| R5 ✅ **Resolved in M1** | Spring AI pins Anthropic SDK 3.8.0. Support for newer request fields (`effort`, adaptive thinking) in `AnthropicChatOptions` is not yet confirmed. | Some model features may not be reachable through Spring AI. | `AnthropicChatOptions.Builder` in 2.1.0 has `effort(OutputConfig.Effort)`, `thinkingAdaptive()` and `toolChoice(ToolChoice)`. We set `effort` from config. |
| R6 | **Anthropic has no embeddings API.** | RAG needs a separate embedding model. | Local ONNX embeddings via `spring-ai-transformers`: free, offline and deterministic. Bedrock Titan embeddings are an alternative. |
| R7 | Boot 4 uses **Jackson 3** (`tools.jackson.databind`). | Old `com.fasterxml.jackson.databind` imports and samples don't compile. | Use Boot-managed Jackson 3 throughout. Jackson 2 annotations (`com.fasterxml.jackson.annotation`) are still used. |
| R8 | Testcontainers 2.x renamed its artifacts. | Old `org.testcontainers:postgresql` resolves to **1.21.4**, mixing versions. | Use `testcontainers-postgresql` / `testcontainers-kafka` only. |
| R9 | Pushing to `SonalRP210/agentic-ai-incident-platform` from this cloud session is **refused**: the Claude GitHub App isn't installed for the repo. | Claude can't push. | The owner installs the app or pushes locally. Either way, pushing needs owner approval. |

## Model choice and cost (estimates, not measurements)

Prices are Anthropic first-party list prices per 1M tokens (input/output). An investigation is assumed to take ~6 model calls, ~50k cumulative input tokens and ~8k output tokens. **These are estimates. Real numbers will be measured in M5.**

| Model | $/1M in / out | Est. per investigation | Est. 60-run eval |
|---|---|---|---|
| `claude-opus-5-5` | $4 / $20 | ~$0.36 | ~$22 |
| `claude-sonnet-5-5` | $2 / $10 | ~$0.18 | ~$11 |
| `claude-haiku-5-5` | $0.10 / $0.50 | ~$0.01 | ~$0.60 |

Automated tests use a **deterministic fake model**, so they cost $0. Live calls are opt-in (`-Plive`). Set a spend limit in the Anthropic Console before the first live call.

## Local resource estimates

| Phase | Processes | RAM | Disk |
|---|---|---|---|
| M1–M3 | 1 JVM (+1 MCP server JVM in M3) | ~1 GB | ~0.5 GB (Maven cache) |
| M4 | + Postgres/pgvector container, ONNX model (~90 MB) | ~2 GB | ~2 GB |
| Stretch | + Kafka (KRaft), Prometheus, Grafana | ~4 GB | ~4 GB |

An 8 GB laptop is enough through M4. 16 GB is comfortable with the full observability stack. Docker is needed from M4 onward.

## Independent exercise

Pick one row from the table above (for example Testcontainers). Prove the version and compatibility claim yourself from the POMs, then record your command and output in `LEARNING_LOG.md`.
