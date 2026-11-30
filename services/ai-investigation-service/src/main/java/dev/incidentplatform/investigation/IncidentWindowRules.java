package dev.incidentplatform.investigation;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Cross-field rules for the incident time window. Single-field rules (not null etc.) are annotations on
 * the API DTO; anything comparing two fields lives here so it is unit-testable without Spring.
 */
public final class IncidentWindowRules {

    public static final Duration MAX_WINDOW = Duration.ofHours(6);

    private IncidentWindowRules() {
    }

    public static List<FieldViolation> validate(Instant windowStart, Instant windowEnd) {
        List<FieldViolation> violations = new ArrayList<>();
        if (windowStart == null || windowEnd == null) {
            return violations; // @NotNull on the DTO reports these
        }

        // ── OWNER EXERCISE (M1) ──────────────────────────────────────────────────────────────
        // Add the rule "windowEnd must be after windowStart" here, reported on field "windowEnd"
        // with message "must be after windowStart". Then enable and complete
        // IncidentWindowRulesTest#rejectsEndBeforeStart and
        // InvestigationApiTest#invalidWindowReturns400WithFieldError (acceptance test 2).
        // Hint: think about what should happen when windowEnd == windowStart.
        // ──────────────────────────────────────────────────────────────────────────────────────

        if (Duration.between(windowStart, windowEnd).compareTo(MAX_WINDOW) > 0) {
            violations.add(new FieldViolation("windowEnd", "window must be at most " + MAX_WINDOW.toHours() + "h"));
        }
        return violations;
    }
}
