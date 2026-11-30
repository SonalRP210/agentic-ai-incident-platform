# Evaluation

Status: **No measurements yet.** This file will hold only *actual* results. The targets below are hypotheses to test, not claims.

## Dataset plan

- **Dev split:** 12 synthetic cases (scenarios 1–7 with variations), used while tuning prompts.
- **Held-out split:** 8 cases, never looked at while tuning, run once per prompt version.
- Each case has a `label.json` with: `expectedCategory`, `acceptableCategories[]`, `expectedTools[]`, `mustAbstain` (bool) and `forbiddenClaims[]`.

## Metrics and scoring (defined before any run)

| Metric | Definition | Target (hypothesis) |
|---|---|---|
| Top-1 cause accuracy | rank-1 `category` ∈ acceptable categories (abstention cases: correct iff abstained) | ≥ 85% |
| Tool selection | `expectedTools ⊆ toolsCalled` and no policy rejections | ≥ 95% |
| Unsupported claims | hypotheses removed by the validator, or matching `forbiddenClaims`, divided by all hypotheses | < 5% |
| Groundedness | share of hypotheses with ≥ 1 valid evidence ref (automatic). A manual sample of 10 checks that the evidence actually supports the claim. | report |
| Completion | runs that end COMPLETED with a valid report | ≥ 90% |
| Latency | p50/p95/p99 wall clock per investigation, with n | record only |
| Tokens / cost | mean input/output tokens; cost at list price | record only |
| Security | unauthorized executions in the security suite | 0 |

With n = 8 held-out cases, one miss moves accuracy by 12.5 points. Results are reported **with n**, and no conclusions are drawn from small differences.

## Results

| Date | Prompt | Model | Split | n | Accuracy | Tools | Unsupported | Completion | p50/p95 | Tokens (mean) | Notes |
|---|---|---|---|---|---|---|---|---|---|---|---|
| — | — | — | — | — | — | — | — | — | — | — | not yet run |
