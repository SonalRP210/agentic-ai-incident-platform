package dev.incidentplatform.report;

public class MalformedReportException extends RuntimeException {
    public MalformedReportException(String message) {
        super(message);
    }

    public MalformedReportException(String message, Throwable cause) {
        super(message, cause);
    }
}
