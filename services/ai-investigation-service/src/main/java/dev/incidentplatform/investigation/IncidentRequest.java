package dev.incidentplatform.investigation;

import java.time.Instant;

/** Domain copy of the submitted incident; decoupled from the API DTO. */
public record IncidentRequest(String service, String symptom, Instant windowStart, Instant windowEnd,
                              String scenarioId) {
}
