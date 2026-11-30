package dev.incidentplatform.audit;

import com.fasterxml.jackson.annotation.JsonInclude;

/** One audit record. Nullable fields are omitted from JSON. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TraceEntry(int seq, TraceType type, String tool, String decision, String evidenceId,
                         Long durationMs, Long inputTokens, Long outputTokens, String detail) {
}
