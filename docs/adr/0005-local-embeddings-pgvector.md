# ADR-0005: Local ONNX embeddings with pgvector

- Status: Proposed
- Date: 2026-11-30

## Context
Anthropic offers no embeddings endpoint. RAG needs an embedding model, and evaluation must be reproducible and free.

## Options
Local ONNX (`spring-ai-starter-model-transformers`, all-MiniLM-L6-v2, 384 dimensions) · Bedrock Titan embeddings · OpenAI embeddings · Ollama.

## Proposed decision
Local ONNX embeddings, stored in `pgvector/pgvector:0.8.7-pg18` via `spring-ai-starter-vector-store-pgvector`.

## Consequences
+ Offline, zero cost, deterministic. Works in CI.
− Lower retrieval quality than large hosted models. Acceptable for a small synthetic corpus, and the gap can be measured in M5.
