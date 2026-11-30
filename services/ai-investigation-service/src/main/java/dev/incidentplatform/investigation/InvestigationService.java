package dev.incidentplatform.investigation;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import dev.incidentplatform.agent.InvestigationOrchestrator;
import dev.incidentplatform.api.CorrelationIdFilter;
import dev.incidentplatform.fixtures.Scenario;
import dev.incidentplatform.fixtures.ScenarioRepository;

/** Use-case layer: validation that needs domain knowledge, lifecycle, and async execution. */
@Service
public class InvestigationService {

    private static final Logger log = LoggerFactory.getLogger(InvestigationService.class);

    private final InvestigationStore store;
    private final ScenarioRepository scenarios;
    private final InvestigationOrchestrator orchestrator;
    private final ThreadPoolExecutor executor;
    private final Clock clock;

    public InvestigationService(InvestigationStore store, ScenarioRepository scenarios,
                                InvestigationOrchestrator orchestrator, ThreadPoolExecutor investigationExecutor,
                                Clock clock) {
        this.store = store;
        this.scenarios = scenarios;
        this.orchestrator = orchestrator;
        this.executor = investigationExecutor;
        this.clock = clock;
    }

    public InvestigationSnapshot submit(IncidentRequest request) {
        List<FieldViolation> violations = new ArrayList<>(
                IncidentWindowRules.validate(request.windowStart(), request.windowEnd()));
        var scenario = scenarios.find(request.scenarioId());
        if (scenario.isEmpty()) {
            violations.add(new FieldViolation("scenarioId", "unknown scenario"));
        } else if (!scenario.get().service().equals(request.service())) {
            violations.add(new FieldViolation("service", "does not match scenario " + request.scenarioId()));
        }
        if (!violations.isEmpty()) {
            throw new RequestValidationException(violations);
        }

        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        var investigation = new Investigation("inv_" + UUID.randomUUID().toString().replace("-", ""),
                correlationId, request, clock);
        store.save(investigation);
        // Snapshot BEFORE handing off: once execute() returns, a worker may already have moved it to RUNNING,
        // and the 202 response must describe the state we accepted (found by a flaky test, see LEARNING_LOG).
        InvestigationSnapshot accepted = investigation.snapshot();
        try {
            executor.execute(() -> run(investigation, scenario.get()));
        } catch (RejectedExecutionException e) {
            store.remove(investigation.id());
            throw new QueueFullException();
        }
        log.info("Investigation {} queued for scenario {}", investigation.id(), request.scenarioId());
        return accepted;
    }

    public InvestigationSnapshot get(String id) {
        return find(id).snapshot();
    }

    public Review review(String id, ReviewDecision decision, String reviewer, String notes) {
        Review review = find(id).review(decision, reviewer, notes);
        log.info("Investigation {} reviewed: {}", id, decision);
        return review;
    }

    private Investigation find(String id) {
        return store.find(id).orElseThrow(() -> new InvestigationNotFoundException(id));
    }

    private void run(Investigation investigation, Scenario scenario) {
        if (investigation.correlationId() != null) {
            MDC.put(CorrelationIdFilter.MDC_KEY, investigation.correlationId());
        }
        try {
            investigation.start();
            InvestigationOutcome outcome = orchestrator.run(investigation.id(), investigation.request(), scenario);
            investigation.finish(outcome);
            log.info("Investigation {} finished: {}", investigation.id(), outcome.status());
        } catch (RuntimeException e) {
            // Last line of defence: a bug must still leave an inspectable FAILED investigation.
            log.error("Investigation {} failed unexpectedly", investigation.id(), e);
            if (!investigation.status().isTerminal()) {
                investigation.fail(new Failure(FailureCode.INTERNAL, e.getClass().getSimpleName()));
            }
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }
    }
}
