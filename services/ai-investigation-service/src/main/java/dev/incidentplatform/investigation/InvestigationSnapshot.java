package dev.incidentplatform.investigation;

import java.time.Instant;
import java.util.List;

import dev.incidentplatform.audit.TraceEntry;
import dev.incidentplatform.evidence.Evidence;
import dev.incidentplatform.report.InvestigationReport;

/** Immutable, consistent view of an {@link Investigation} taken under its lock. */
public record InvestigationSnapshot(String id, String correlationId, IncidentRequest request,
                                    InvestigationStatus status, InvestigationReport report, Failure failure,
                                    List<Evidence> evidence, List<TraceEntry> trace, Usage usage,
                                    ModelInfo model, Review review, Instant createdAt, Instant updatedAt) {
}
