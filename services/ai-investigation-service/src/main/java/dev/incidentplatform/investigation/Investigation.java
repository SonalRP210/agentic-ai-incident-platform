package dev.incidentplatform.investigation;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

import dev.incidentplatform.audit.TraceEntry;
import dev.incidentplatform.evidence.Evidence;
import dev.incidentplatform.report.InvestigationReport;

/**
 * Aggregate root. Mutable lifecycle state is guarded by {@code this}; readers take a {@link #snapshot()}.
 * All status changes go through {@link #transitionTo(InvestigationStatus)} so illegal moves fail loudly.
 */
public class Investigation {

    private final String id;
    private final String correlationId;
    private final IncidentRequest request;
    private final Instant createdAt;
    private final Clock clock;

    private InvestigationStatus status = InvestigationStatus.QUEUED;
    private InvestigationReport report;
    private Failure failure;
    private List<Evidence> evidence = List.of();
    private List<TraceEntry> trace = List.of();
    private Usage usage = Usage.NONE;
    private ModelInfo model;
    private Review review;
    private Instant updatedAt;

    public Investigation(String id, String correlationId, IncidentRequest request, Clock clock) {
        this.id = Objects.requireNonNull(id);
        this.correlationId = correlationId;
        this.request = Objects.requireNonNull(request);
        this.clock = clock;
        this.createdAt = clock.instant();
        this.updatedAt = createdAt;
    }

    public String id() {
        return id;
    }

    public String correlationId() {
        return correlationId;
    }

    public IncidentRequest request() {
        return request;
    }

    public synchronized InvestigationStatus status() {
        return status;
    }

    public synchronized void start() {
        transitionTo(InvestigationStatus.RUNNING);
    }

    /** Applies the orchestrator's result. The outcome's status must be terminal. */
    public synchronized void finish(InvestigationOutcome outcome) {
        if (!outcome.status().isTerminal()) {
            throw new IllegalArgumentException("finish() needs a terminal status, got " + outcome.status());
        }
        transitionTo(outcome.status());
        this.report = outcome.report();
        this.failure = outcome.failure();
        this.evidence = List.copyOf(outcome.evidence());
        this.trace = List.copyOf(outcome.trace());
        this.usage = outcome.usage();
        this.model = outcome.model();
    }

    /** Used when something outside the orchestrator breaks (bug, rejected task). */
    public synchronized void fail(Failure failure) {
        transitionTo(InvestigationStatus.FAILED);
        this.failure = failure;
    }

    /** Reviews are allowed once, and only after a terminal status (409 otherwise). */
    public synchronized Review review(ReviewDecision decision, String reviewer, String notes) {
        if (!status.isTerminal()) {
            throw new ReviewConflictException("Investigation " + id + " is " + status + "; review needs a terminal status");
        }
        if (review != null) {
            throw new ReviewConflictException("Investigation " + id + " was already reviewed");
        }
        review = new Review(decision, reviewer, notes, clock.instant());
        updatedAt = review.reviewedAt();
        return review;
    }

    public synchronized InvestigationSnapshot snapshot() {
        return new InvestigationSnapshot(id, correlationId, request, status, report, failure, evidence, trace,
                usage, model, review, createdAt, updatedAt);
    }

    private void transitionTo(InvestigationStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new InvalidStateTransitionException(status, next);
        }
        status = next;
        updatedAt = clock.instant();
    }
}
