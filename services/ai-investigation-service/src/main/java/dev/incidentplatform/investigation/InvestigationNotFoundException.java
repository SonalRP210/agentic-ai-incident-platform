package dev.incidentplatform.investigation;

public class InvestigationNotFoundException extends RuntimeException {
    public InvestigationNotFoundException(String id) {
        super("No investigation with id " + id);
    }
}
