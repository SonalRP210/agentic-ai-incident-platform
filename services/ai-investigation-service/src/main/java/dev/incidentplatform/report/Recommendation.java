package dev.incidentplatform.report;

import jakarta.validation.constraints.NotBlank;

/** Advice for a human. There is deliberately no code path that executes a recommendation. */
public record Recommendation(@NotBlank String action, Integer relatedHypothesis, Risk risk) {
}
