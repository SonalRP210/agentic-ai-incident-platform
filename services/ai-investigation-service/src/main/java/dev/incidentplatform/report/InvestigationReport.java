package dev.incidentplatform.report;

import java.util.List;

/** Validated report: every evidence ID in it exists in the investigation's ledger. */
public record InvestigationReport(Outcome outcome, List<Hypothesis> hypotheses,
                                  List<Recommendation> recommendations, List<String> missingEvidence,
                                  List<ValidationIssue> validationIssues) {
}
