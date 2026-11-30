package dev.incidentplatform.investigation;

import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle of an investigation (docs/DATA_MODEL.md):
 * <pre>QUEUED -> RUNNING -> {COMPLETED | PARTIAL | FAILED}</pre>
 * Terminal states have no outgoing transitions.
 */
public enum InvestigationStatus {
    QUEUED, RUNNING, COMPLETED, PARTIAL, FAILED;

    public Set<InvestigationStatus> allowedNext() {
        return switch (this) {
            case QUEUED -> EnumSet.of(RUNNING, FAILED);
            case RUNNING -> EnumSet.of(COMPLETED, PARTIAL, FAILED);
            case COMPLETED, PARTIAL, FAILED -> EnumSet.noneOf(InvestigationStatus.class);
        };
    }

    public boolean canTransitionTo(InvestigationStatus next) {
        return allowedNext().contains(next);
    }

    public boolean isTerminal() {
        return allowedNext().isEmpty();
    }
}
