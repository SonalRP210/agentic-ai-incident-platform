package dev.incidentplatform.agent;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import dev.incidentplatform.audit.TraceRecorder;
import dev.incidentplatform.evidence.Evidence;
import dev.incidentplatform.evidence.EvidenceLedger;
import dev.incidentplatform.fixtures.Scenario;
import dev.incidentplatform.investigation.Failure;
import dev.incidentplatform.investigation.FailureCode;
import dev.incidentplatform.investigation.IncidentRequest;
import dev.incidentplatform.investigation.InvestigationOutcome;
import dev.incidentplatform.investigation.InvestigationStatus;
import dev.incidentplatform.investigation.ModelInfo;
import dev.incidentplatform.investigation.Usage;
import dev.incidentplatform.model.ConversationMessage;
import dev.incidentplatform.model.ConversationMessage.AssistantTurn;
import dev.incidentplatform.model.ConversationMessage.ToolResult;
import dev.incidentplatform.model.ConversationMessage.ToolResults;
import dev.incidentplatform.model.ConversationMessage.UserText;
import dev.incidentplatform.model.ModelGateway;
import dev.incidentplatform.model.ModelRequest;
import dev.incidentplatform.model.ModelTurn;
import dev.incidentplatform.model.ModelUnavailableException;
import dev.incidentplatform.model.ToolCall;
import dev.incidentplatform.report.InvestigationReport;
import dev.incidentplatform.report.MalformedReportException;
import dev.incidentplatform.report.ReportParser;
import dev.incidentplatform.report.ReportValidator;
import dev.incidentplatform.tools.InvestigationScope;
import dev.incidentplatform.tools.PolicyDecision;
import dev.incidentplatform.tools.ToolExecutor;
import dev.incidentplatform.tools.ToolOutput;
import dev.incidentplatform.tools.ToolPolicy;
import dev.incidentplatform.tools.ToolRegistry;

/**
 * The bounded agent loop (docs/AI_AGENT_DESIGN.md §2, ADR-0003).
 *
 * <pre>
 * loop:
 *   budget spent?  -> one last turn with tool_choice=none, then stop (PARTIAL)
 *   ask the model  -> final text? stop : for each tool call: policy -> execute -> ledger
 * validate report  -> COMPLETED | PARTIAL | FAILED
 * </pre>
 * The model chooses <em>which</em> tools to request; this class decides <em>whether</em> they run.
 */
@Component
public class InvestigationOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(InvestigationOrchestrator.class);

    private final ModelGateway model;
    private final ToolRegistry registry;
    private final ToolPolicy policy;
    private final ToolExecutor executor;
    private final ReportParser parser;
    private final ReportValidator validator;
    private final PromptLibrary prompts;
    private final AgentProperties limits;
    private final Clock clock;

    public InvestigationOrchestrator(ModelGateway model, ToolRegistry registry, ToolPolicy policy,
                                     ToolExecutor executor, ReportParser parser, ReportValidator validator,
                                     PromptLibrary prompts, AgentProperties limits, Clock clock) {
        this.model = model;
        this.registry = registry;
        this.policy = policy;
        this.executor = executor;
        this.parser = parser;
        this.validator = validator;
        this.prompts = prompts;
        this.limits = limits;
        this.clock = clock;
    }

    public InvestigationOutcome run(String investigationId, IncidentRequest request, Scenario scenario) {
        var scope = InvestigationScope.of(request, scenario);
        var ledger = new EvidenceLedger(clock);
        var trace = new TraceRecorder();
        var budget = new Budget(limits, clock);
        var run = new RunState();
        var metadata = Map.of("investigationId", investigationId, "scenarioId", scenario.scenarioId());

        List<ConversationMessage> conversation = new ArrayList<>();
        conversation.add(new UserText(prompts.incident(request, scope)));

        ModelTurn finalTurn = null;
        String exhaustedBecause = null;
        try {
            while (true) {
                boolean allowTools = exhaustedBecause == null;
                if (allowTools) {
                    Optional<String> spent = budget.exhaustion();
                    if (spent.isPresent()) {
                        exhaustedBecause = spent.get();
                        allowTools = false;
                        trace.budget(exhaustedBecause);
                        conversation.add(new UserText(prompts.budgetExhausted(exhaustedBecause)));
                    }
                }

                ModelTurn turn = callModel(new ModelRequest(prompts.systemPrompt(), List.copyOf(conversation),
                        registry.specs(), allowTools, metadata), budget, trace, run);
                conversation.add(new AssistantTurn(turn.text(), turn.isFinal() ? List.of() : turn.toolCalls()));

                if (turn.isFinal()) {
                    finalTurn = turn;
                    break;
                }
                if (!allowTools) {
                    // Asked to stop calling tools and it still did: nothing usable. Do not execute them.
                    trace.validation("model requested tools after budget exhaustion; ignored");
                    break;
                }
                conversation.add(executeToolCalls(turn.toolCalls(), scope, ledger, trace, run));
            }
        } catch (ModelUnavailableException e) {
            log.warn("Investigation {}: model unavailable: {}", investigationId, e.getMessage());
            return outcome(InvestigationStatus.FAILED, null,
                    new Failure(FailureCode.MODEL_UNAVAILABLE, e.getMessage()), ledger, trace, budget, run);
        }

        if (finalTurn == null) {
            return outcome(InvestigationStatus.FAILED, null,
                    new Failure(FailureCode.BUDGET_EXHAUSTED, exhaustedBecause + "; no final report"),
                    ledger, trace, budget, run);
        }

        InvestigationReport report;
        try {
            report = validator.validate(parser.parse(finalTurn.text()), ledger);
        } catch (MalformedReportException e) {
            trace.validation(e.getMessage());
            return outcome(InvestigationStatus.FAILED, null, new Failure(FailureCode.MALFORMED_OUTPUT, e.getMessage()),
                    ledger, trace, budget, run);
        }
        report.validationIssues().forEach(i -> trace.validation(i.code() + ": " + i.detail()));

        if (exhaustedBecause != null) {
            return outcome(InvestigationStatus.PARTIAL, report,
                    new Failure(FailureCode.BUDGET_EXHAUSTED, exhaustedBecause), ledger, trace, budget, run);
        }
        return outcome(InvestigationStatus.COMPLETED, report, null, ledger, trace, budget, run);
    }

    private ModelTurn callModel(ModelRequest request, Budget budget, TraceRecorder trace, RunState run) {
        long t0 = System.nanoTime();
        try {
            ModelTurn turn = model.next(request);
            budget.recordTurn(turn.inputTokens(), turn.outputTokens());
            run.addTokens(turn.inputTokens(), turn.outputTokens());
            trace.modelCall(millisSince(t0), turn.inputTokens(), turn.outputTokens(),
                    turn.isFinal() ? "final answer" : turn.toolCalls().size() + " tool call(s) requested");
            return turn;
        } catch (ModelUnavailableException e) {
            budget.recordTurn(null, null);
            trace.modelCall(millisSince(t0), null, null, "error: " + e.getMessage());
            throw e;
        } finally {
            run.modelCalls++;
        }
    }

    private ToolResults executeToolCalls(List<ToolCall> calls, InvestigationScope scope, EvidenceLedger ledger,
                                         TraceRecorder trace, RunState run) {
        List<ToolResult> results = new ArrayList<>();
        for (ToolCall call : calls) {
            PolicyDecision decision = policy.authorize(call, scope);
            if (!decision.allowed()) {
                trace.policyRejection(call.name(), decision.reason());
                results.add(new ToolResult(call.id(), call.name(), "POLICY_REJECTED: " + decision.reason(), true));
                continue;
            }
            long t0 = System.nanoTime();
            run.toolCalls++;
            try {
                ToolOutput out = executor.run(decision, scope, limits.toolTimeout());
                Evidence e = ledger.record(call.name(), out.source(), decision.arguments().toString(),
                        out.summary(), out.payload());
                trace.toolCall(call.name(), e.id(), millisSince(t0), null);
                results.add(new ToolResult(call.id(), call.name(), prompts.evidence(e), false));
            } catch (ToolExecutor.ToolFailure f) {
                trace.toolCall(call.name(), null, millisSince(t0), f.getMessage());
                results.add(new ToolResult(call.id(), call.name(), "TOOL_ERROR: " + f.getMessage(), true));
            }
        }
        return new ToolResults(results);
    }

    private InvestigationOutcome outcome(InvestigationStatus status, InvestigationReport report, Failure failure,
                                         EvidenceLedger ledger, TraceRecorder trace, Budget budget, RunState run) {
        var usage = new Usage(run.modelCalls, run.toolCalls, run.inputTokens, run.outputTokens,
                budget.elapsed().toMillis());
        var info = new ModelInfo(model.provider(), model.modelId(), PromptLibrary.VERSION);
        return new InvestigationOutcome(status, report, failure, ledger.all(), trace.all(), usage, info);
    }

    private static long millisSince(long t0) {
        return (System.nanoTime() - t0) / 1_000_000;
    }

    /** Counters for the usage block; token sums stay null if the provider never reports them. */
    private static final class RunState {
        int modelCalls;
        int toolCalls;
        Long inputTokens;
        Long outputTokens;

        void addTokens(Long in, Long out) {
            if (in != null) {
                inputTokens = (inputTokens == null ? 0 : inputTokens) + in;
            }
            if (out != null) {
                outputTokens = (outputTokens == null ? 0 : outputTokens) + out;
            }
        }
    }
}
