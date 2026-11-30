package dev.incidentplatform.investigation;

import java.util.List;

public class RequestValidationException extends RuntimeException {
    private final List<FieldViolation> violations;

    public RequestValidationException(List<FieldViolation> violations) {
        super("Invalid request: " + violations);
        this.violations = List.copyOf(violations);
    }

    public List<FieldViolation> violations() {
        return violations;
    }
}
