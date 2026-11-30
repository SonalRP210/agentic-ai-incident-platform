package dev.incidentplatform.api.dto;

import java.time.Instant;
import java.util.List;

import dev.incidentplatform.audit.TraceEntry;
import dev.incidentplatform.evidence.Evidence;
import dev.incidentplatform.investigation.Failure;
import dev.incidentplatform.investigation.IncidentRequest;
import dev.incidentplatform.investigation.InvestigationSnapshot;
import dev.incidentplatform.investigation.InvestigationStatus;
import dev.incidentplatform.investigation.ModelInfo;
import dev.incidentplatform.investigation.Review;
import dev.incidentplatform.investigation.ReviewStatus;
import dev.incidentplatform.investigation.Usage;
import dev.incidentplatform.report.Hypothesis;
import dev.incidentplatform.report.Outcome;
import dev.incidentplatform.report.Recommendation;
import dev.incidentplatform.report.ValidationIssue;

/** Response body for GET /api/v1/investigations/{id}. */
public record InvestigationView(
        String investigationId,
        String correlationId,
        InvestigationStatus status,
        Outcome outcome,
        IncidentRequest request,
        List<Hypothesis> hypotheses,
        List<Recommendation> recommendations,
        List<String> missingEvidence,
        List<EvidenceView> evidence,
        List<ValidationIssue> validationIssues,
        ReviewView review,
        ModelInfo model,
        Usage usage,
        Failure failure,
        List<TraceEntry> trace,
        Instant createdAt,
        Instant updatedAt) {

    public record EvidenceView(String id, String tool, String source, Instant collectedAt, String summary,
                               String payload, boolean truncated) {
        static EvidenceView from(Evidence e) {
            return new EvidenceView(e.id(), e.tool(), e.source(), e.collectedAt(), e.summary(), e.payload(),
                    e.truncated());
        }
    }

    public record ReviewView(ReviewStatus status, String reviewer, String notes, Instant reviewedAt) {
        static ReviewView from(Review r) {
            return r == null
                    ? new ReviewView(ReviewStatus.PENDING, null, null, null)
                    : new ReviewView(r.decision().toStatus(), r.reviewer(), r.notes(), r.reviewedAt());
        }
    }

    public static InvestigationView from(InvestigationSnapshot s) {
        var report = s.report();
        return new InvestigationView(
                s.id(), s.correlationId(), s.status(), report == null ? null : report.outcome(), s.request(),
                report == null ? List.of() : report.hypotheses(),
                report == null ? List.of() : report.recommendations(),
                report == null ? List.of() : report.missingEvidence(),
                s.evidence().stream().map(EvidenceView::from).toList(),
                report == null ? List.of() : report.validationIssues(),
                ReviewView.from(s.review()), s.model(), s.usage(), s.failure(), s.trace(),
                s.createdAt(), s.updatedAt());
    }
}
