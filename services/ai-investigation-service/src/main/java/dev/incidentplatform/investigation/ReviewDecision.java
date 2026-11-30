package dev.incidentplatform.investigation;

public enum ReviewDecision {
    ACCEPTED, REJECTED;

    public ReviewStatus toStatus() {
        return this == ACCEPTED ? ReviewStatus.ACCEPTED : ReviewStatus.REJECTED;
    }
}
