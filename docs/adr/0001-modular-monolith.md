# ADR-0001: Modular monolith with one MCP server

- Status: Proposed
- Date: 2026-11-30

## Context
One developer, four weeks, learning-focused. The brief says to avoid a service per technology.

## Decision
A single Spring Boot service with package-level modules (`api`, `investigation`, `agent`, `model`, `tools`, `evidence`, `report`, `audit`, `retrieval`). One separately deployed MCP server from M3, because the protocol exercise needs a real process boundary.

## Consequences
+ Simple to run, debug and test; one deployable.
+ Module boundaries can still be enforced (review, optional ArchUnit).
− No independent scaling. That doesn't matter for this scope.
− Discipline is needed to keep Spring AI types inside the adapters.
