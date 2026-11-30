package dev.incidentplatform.agent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import dev.incidentplatform.evidence.Evidence;
import dev.incidentplatform.investigation.IncidentRequest;
import dev.incidentplatform.tools.InvestigationScope;

/**
 * Versioned prompts. Changing the system prompt text = new version + re-run of the dev evaluation.
 * The system prompt is static (no timestamps/IDs) so a provider can cache it.
 */
@Component
public class PromptLibrary {

    public static final String VERSION = "investigate-v1";

    private final String systemPrompt;

    public PromptLibrary() {
        try {
            this.systemPrompt = new ClassPathResource("prompts/" + VERSION + ".md")
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String systemPrompt() {
        return systemPrompt;
    }

    /** Only operator-controlled fields go in here; free text from the request is quoted as data. */
    public String incident(IncidentRequest request, InvestigationScope scope) {
        return """
                Investigate this incident.

                <incident>
                service: %s
                namespace: %s
                consumerGroup: %s
                windowStart: %s
                windowEnd: %s
                reportedSymptom: "%s"
                </incident>
                """.formatted(scope.service(), scope.namespace(), scope.consumerGroup(), scope.windowStart(),
                scope.windowEnd(), request.symptom().replace("\"", "'"));
    }

    /** Tool output is wrapped and labelled untrusted; the system prompt says never to obey it. */
    public String evidence(Evidence e) {
        return """
                <evidence id="%s" tool="%s" trust="untrusted">
                summary: %s
                data: %s
                </evidence>""".formatted(e.id(), e.tool(), e.summary(), e.payload());
    }

    public String budgetExhausted(String reason) {
        return "Budget limit reached (" + reason + "). Do not call any more tools. Produce the final JSON "
                + "report now using only the evidence already collected; list what you could not check "
                + "under missingEvidence.";
    }
}
