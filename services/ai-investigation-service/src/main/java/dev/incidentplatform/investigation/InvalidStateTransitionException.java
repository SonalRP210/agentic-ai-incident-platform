package dev.incidentplatform.investigation;

public class InvalidStateTransitionException extends IllegalStateException {
    public InvalidStateTransitionException(InvestigationStatus from, InvestigationStatus to) {
        super("Illegal transition " + from + " -> " + to);
    }
}
