package dev.incidentplatform.report;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import org.springframework.stereotype.Component;

import dev.incidentplatform.evidence.EvidenceLedger;

/**
 * Independent check of the model's report (FR-03, PRD G2). Two stages:
 * <ol>
 *   <li>Structure: required fields present. Failure here = malformed output.</li>
 *   <li>Grounding: every cited evidence ID must exist in the ledger. Unknown IDs are dropped and
 *       recorded; a hypothesis left with no valid evidence is removed; with none left, the outcome is
 *       INSUFFICIENT_EVIDENCE (FR-09). The model is never trusted to cite correctly.</li>
 * </ol>
 */
@Component
public class ReportValidator {

    private final Validator validator;

    public ReportValidator(Validator validator) {
        this.validator = validator;
    }

    public InvestigationReport validate(ModelReport report, EvidenceLedger ledger) {
        Set<ConstraintViolation<ModelReport>> violations = validator.validate(report);
        if (!violations.isEmpty()) {
            String detail = violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; "));
            throw new MalformedReportException("Report failed schema validation: " + detail);
        }

        List<ValidationIssue> issues = new ArrayList<>();
        List<Hypothesis> ordered = report.hypotheses().stream()
                .sorted(Comparator.comparing(h -> h.rank() == null ? Integer.MAX_VALUE : h.rank()))
                .toList();

        // Map original rank -> new rank so recommendations can follow their hypothesis.
        List<Hypothesis> kept = new ArrayList<>();
        List<Integer> keptOriginalRanks = new ArrayList<>();
        for (int i = 0; i < ordered.size(); i++) {
            Hypothesis h = ordered.get(i);
            int originalRank = h.rank() == null ? i + 1 : h.rank();
            List<String> valid = new ArrayList<>();
            for (String id : h.evidenceIds()) {
                if (ledger.contains(id)) {
                    if (!valid.contains(id)) {
                        valid.add(id);
                    }
                } else {
                    issues.add(new ValidationIssue("UNKNOWN_EVIDENCE_REF",
                            id + " cited by hypothesis " + originalRank + "; removed"));
                }
            }
            if (valid.isEmpty()) {
                issues.add(new ValidationIssue("UNSUPPORTED_HYPOTHESIS",
                        "hypothesis " + originalRank + " has no valid evidence; removed"));
                continue;
            }
            kept.add(h.withRankAndEvidence(kept.size() + 1, valid));
            keptOriginalRanks.add(originalRank);
        }

        List<Recommendation> recommendations = new ArrayList<>();
        for (Recommendation r : report.recommendations()) {
            if (r.relatedHypothesis() == null) {
                recommendations.add(r);
                continue;
            }
            int idx = keptOriginalRanks.indexOf(r.relatedHypothesis());
            if (idx < 0) {
                issues.add(new ValidationIssue("ORPHAN_RECOMMENDATION",
                        "recommendation for removed hypothesis " + r.relatedHypothesis() + "; removed"));
            } else {
                recommendations.add(new Recommendation(r.action(), idx + 1, r.risk()));
            }
        }

        Outcome outcome = kept.isEmpty() ? Outcome.INSUFFICIENT_EVIDENCE : Outcome.ROOT_CAUSE_IDENTIFIED;
        List<String> missing = report.missingEvidence() == null ? List.of() : List.copyOf(report.missingEvidence());
        return new InvestigationReport(outcome, List.copyOf(kept), List.copyOf(recommendations), missing,
                List.copyOf(issues));
    }
}
