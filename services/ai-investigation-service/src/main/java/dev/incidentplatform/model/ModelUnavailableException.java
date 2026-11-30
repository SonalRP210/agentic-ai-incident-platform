package dev.incidentplatform.model;

/** Provider could not produce a turn (network, 5xx, rate limit after SDK retries, refusal...). */
public class ModelUnavailableException extends RuntimeException {
    public ModelUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public ModelUnavailableException(String message) {
        super(message);
    }
}
