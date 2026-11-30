package dev.incidentplatform.report;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record Hypothesis(
        Integer rank,
        @NotBlank String cause,
        @NotNull CauseCategory category,
        @NotBlank String rationale,
        @NotNull List<String> evidenceIds,
        @NotNull Uncertainty uncertainty,
        String wouldChangeMyMind) {

    public Hypothesis withRankAndEvidence(int newRank, List<String> ids) {
        return new Hypothesis(newRank, cause, category, rationale, List.copyOf(ids), uncertainty, wouldChangeMyMind);
    }
}
