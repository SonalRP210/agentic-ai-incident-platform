# ADR-0003: Our orchestrator owns the agent loop

- Status: Proposed
- Date: 2026-11-30

## Context
The brief requires step, token, time and cost budgets, authorization outside the model, evidence IDs per tool call, and explicit PARTIAL/FAILED states. Spring AI can execute tool calls automatically (`ToolCallAdvisor`, `ToolCallingManager`). Verification found that the 1.x switch `internalToolExecutionEnabled` is not present in `ToolCallingChatOptions` 2.1.0 (risk R2).

## Decision
`InvestigationOrchestrator` drives the loop. Spring AI is used for model I/O and tool-schema rendering only. Tool-call requests come back to our code, which runs policy → execute → ledger → next turn.

## Consequences
+ Every control the brief requires sits in one plain-Java class with unit tests.
+ Maximum learning value: the owner writes and understands the loop.
− More code than the framework default. We depend on finding the right 2.1 mechanism for user-controlled execution. The M1 spike decides it; if no clean mechanism exists, the `SpringAiModelGateway` adapter registers tool definitions without executable callbacks.
