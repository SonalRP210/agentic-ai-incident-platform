package dev.incidentplatform.tools;

import java.time.Instant;

import dev.incidentplatform.fixtures.Scenario;
import dev.incidentplatform.investigation.IncidentRequest;

/** What one investigation is allowed to look at. Enforced by {@link ToolPolicy}, not by the prompt. */
public record InvestigationScope(String scenarioId, String service, String namespace, String consumerGroup,
                                 Instant windowStart, Instant windowEnd) {

    public static InvestigationScope of(IncidentRequest request, Scenario scenario) {
        return new InvestigationScope(scenario.scenarioId(), scenario.service(), scenario.namespace(),
                scenario.consumerGroup(), request.windowStart(), request.windowEnd());
    }

    public boolean covers(Instant from, Instant to) {
        return !from.isBefore(windowStart) && !to.isAfter(windowEnd);
    }
}
