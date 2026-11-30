package dev.incidentplatform.api.dto;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import dev.incidentplatform.investigation.IncidentRequest;

/**
 * API contract for POST /api/v1/investigations (docs/API_SPECIFICATION.md).
 * Single-field rules live here as annotations; cross-field rules (the time window) live in
 * {@link dev.incidentplatform.investigation.IncidentWindowRules}.
 */
public record CreateInvestigationRequest(
        @NotBlank @Pattern(regexp = "^[a-z0-9-]{1,63}$", message = "must match ^[a-z0-9-]{1,63}$") String service,
        @NotBlank @Size(max = 500) String symptom,
        @NotNull Instant windowStart,
        @NotNull Instant windowEnd,
        @NotBlank @Pattern(regexp = "^[a-z0-9-]{1,64}$", message = "must match ^[a-z0-9-]{1,64}$") String scenarioId) {

    public IncidentRequest toDomain() {
        return new IncidentRequest(service, symptom, windowStart, windowEnd, scenarioId);
    }
}
