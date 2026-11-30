package dev.incidentplatform.report;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** The final answer exactly as the model produced it: untrusted until {@link ReportValidator} has run. */
public record ModelReport(
        @NotNull List<@Valid @NotNull Hypothesis> hypotheses,
        @NotNull List<@Valid @NotNull Recommendation> recommendations,
        List<String> missingEvidence) {
}
