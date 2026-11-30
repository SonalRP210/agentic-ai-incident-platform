package dev.incidentplatform.investigation;

public class QueueFullException extends RuntimeException {
    public QueueFullException() {
        super("Investigation queue is full; retry later");
    }
}
