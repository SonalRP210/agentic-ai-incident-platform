# ADR-0002: First model provider (decision D1)

- Status: Proposed, awaiting owner choice
- Date: 2026-11-30

## Context
The roadmap ranks AWS Bedrock as the first cloud priority. The brief allows Anthropic or OpenAI first "depending on access and cost". Spring AI 2.1.0 provides `spring-ai-starter-model-anthropic` (Anthropic Java SDK 3.8.0) and `spring-ai-starter-model-bedrock-converse` (AWS SDK 2.55.14).

## Options
1. **Anthropic API first.** Setup is one environment variable. The Messages API exposes model features directly. It's not AWS-native.
2. **Bedrock Converse first.** AWS-native and covers the roadmap priority. Needs IAM credentials, region and model-access enablement, and Bedrock pricing differs from Anthropic's.

## Proposed decision
Option 1 for M1–M4. Add Bedrock Converse behind the same `ModelGateway` in M5 and compare on the same dataset (FR-07).

## Consequences
The provider-agnostic `ModelGateway` must not expose Anthropic-specific types. Provider-specific options (effort and similar) live in adapter configuration.
