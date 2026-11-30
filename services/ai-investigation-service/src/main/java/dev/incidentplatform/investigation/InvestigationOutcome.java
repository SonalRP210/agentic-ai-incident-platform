package dev.incidentplatform.investigation;

import java.util.List;

import dev.incidentplatform.audit.TraceEntry;
import dev.incidentplatform.evidence.Evidence;
import dev.incidentplatform.report.InvestigationReport;

/** What the orchestrator hands back when a run ends, whatever the result. */
public record InvestigationOutcome(InvestigationStatus status, InvestigationReport report, Failure failure,
                                   List<Evidence> evidence, List<TraceEntry> trace, Usage usage,
                                   ModelInfo model) {
}
