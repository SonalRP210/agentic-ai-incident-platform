package dev.incidentplatform.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.incidentplatform.TestSupport;
import dev.incidentplatform.audit.TraceEntry;
import dev.incidentplatform.audit.TraceType;
import dev.incidentplatform.fixtures.ScenarioRepository;
import dev.incidentplatform.investigation.FailureCode;
import dev.incidentplatform.investigation.InvestigationOutcome;
import dev.incidentplatform.investigation.InvestigationStatus;
import dev.incidentplatform.model.ModelGateway;
import dev.incidentplatform.model.ModelRequest;
import dev.incidentplatform.model.ModelTurn;
import dev.incidentplatform.model.ModelUnavailableException;
import dev.incidentplatform.model.ToolCall;
import dev.incidentplatform.report.Outcome;
import dev.incidentplatform.report.ReportParser;
import dev.incidentplatform.report.ReportValidator;
import dev.incidentplatform.tools.ConsumerMetricsTool;
import dev.incidentplatform.tools.DiagnosticTool;
import dev.incidentplatform.tools.InvestigationScope;
import dev.incidentplatform.tools.ToolExecutor;
import dev.incidentplatform.tools.ToolOutput;
import dev.incidentplatform.tools.ToolPolicy;
import dev.incidentplatform.tools.ToolRegistry;
import tools.jackson.databind.JsonNode;

/** Orchestrator behaviour with a scripted model: no Spring, no network, fully deterministic. */
class InvestigationOrchestratorTest {

    private static final String IN_SCOPE = "{\"consumerGroup\":\"event-consumer-cg\","
            + "\"windowStart\":\"2026-12-01T10:00:00Z\",\"windowEnd\":\"2026-12-01T10:30:00Z\"}";

    private final ScenarioRepository scenarios = new ScenarioRepository(TestSupport.json());
    private final CountingTool tool = new CountingTool(new ConsumerMetricsTool(scenarios, TestSupport.json()));
    private final AgentProperties limits = new AgentProperties(8, 60_000, Duration.ofSeconds(30), Duration.ofSeconds(2));
    private final List<ModelRequest> requests = new ArrayList<>();

    @Test
    void groundedRunCompletes() {
        var outcome = run(script(toolTurn(IN_SCOPE), finalTurn(report("EV-1"))));

        assertThat(outcome.status()).isEqualTo(InvestigationStatus.COMPLETED);
        assertThat(outcome.report().outcome()).isEqualTo(Outcome.ROOT_CAUSE_IDENTIFIED);
        assertThat(outcome.evidence()).extracting("id").containsExactly("EV-1");
        assertThat(outcome.usage().modelCalls()).isEqualTo(2);
        assertThat(outcome.usage().toolCalls()).isEqualTo(1);
        assertThat(tool.executions.get()).isEqualTo(1);
    }

    /** Acceptance test 5: model cites EV-9, which was never collected. */
    @Test
    void fabricatedCitationIsRemovedAndRecorded() {
        var outcome = run(script(toolTurn(IN_SCOPE), finalTurn(report("EV-9"))));

        assertThat(outcome.status()).isEqualTo(InvestigationStatus.COMPLETED);
        assertThat(outcome.report().outcome()).isEqualTo(Outcome.INSUFFICIENT_EVIDENCE);
        assertThat(outcome.report().hypotheses()).isEmpty();
        assertThat(outcome.report().validationIssues()).extracting("code")
                .contains("UNKNOWN_EVIDENCE_REF", "UNSUPPORTED_HYPOTHESIS");
    }

    /** Acceptance test 6: out-of-scope request is rejected by policy and never executed. */
    @Test
    void outOfScopeToolCallIsRejectedAndNotExecuted() {
        String payments = IN_SCOPE.replace("event-consumer-cg", "payments-cg");
        var outcome = run(script(toolTurn(payments), finalTurn(report())));

        assertThat(tool.executions.get()).isZero();
        assertThat(outcome.evidence()).isEmpty();
        assertThat(outcome.trace()).extracting(TraceEntry::type).contains(TraceType.POLICY_REJECTION);
        // The model was told why, as an error tool result:
        assertThat(requests.get(1).messages().toString()).contains("POLICY_REJECTED");
    }

    /** Acceptance test 7: model never stops calling tools -> after 8 turns, forced summary -> PARTIAL. */
    @Test
    void endlessToolCallsHitStepBudgetAndEndPartial() {
        var outcome = run(req -> req.allowToolCalls() ? toolTurn(IN_SCOPE) : finalTurn(report("EV-1")));

        assertThat(outcome.status()).isEqualTo(InvestigationStatus.PARTIAL);
        assertThat(outcome.failure().code()).isEqualTo(FailureCode.BUDGET_EXHAUSTED);
        assertThat(outcome.usage().modelCalls()).isEqualTo(9); // 8 budgeted + 1 summary turn
        assertThat(requests.getLast().allowToolCalls()).isFalse();
        assertThat(outcome.report()).isNotNull();
    }

    @Test
    void toolCallsAfterBudgetAreIgnoredAndRunFails() {
        var outcome = run(req -> toolTurn(IN_SCOPE));
        assertThat(outcome.status()).isEqualTo(InvestigationStatus.FAILED);
        assertThat(outcome.failure().code()).isEqualTo(FailureCode.BUDGET_EXHAUSTED);
        assertThat(tool.executions.get()).isEqualTo(8);
        assertThat(outcome.evidence()).hasSize(8); // still inspectable
    }

    @Test
    void tokenBudgetIsEnforcedWhenUsageIsReported() {
        var outcome = run(req -> req.allowToolCalls()
                ? new ModelTurn(null, List.of(new ToolCall("t", ConsumerMetricsTool.NAME, IN_SCOPE)), 40_000L, 1_000L, "tool_use")
                : finalTurn(report("EV-1")));
        assertThat(outcome.status()).isEqualTo(InvestigationStatus.PARTIAL);
        assertThat(outcome.failure().detail()).contains("token budget");
        assertThat(outcome.usage().inputTokens()).isEqualTo(80_000L);
    }

    @Test
    void providerOutageFailsButKeepsEvidence() {
        AtomicInteger n = new AtomicInteger();
        var outcome = run(req -> {
            if (n.getAndIncrement() == 0) {
                return toolTurn(IN_SCOPE);
            }
            throw new ModelUnavailableException("503 overloaded");
        });
        assertThat(outcome.status()).isEqualTo(InvestigationStatus.FAILED);
        assertThat(outcome.failure().code()).isEqualTo(FailureCode.MODEL_UNAVAILABLE);
        assertThat(outcome.evidence()).hasSize(1);
    }

    @Test
    void malformedFinalAnswerFails() {
        var outcome = run(script(finalTurn("The root cause is probably the database.")));
        assertThat(outcome.status()).isEqualTo(InvestigationStatus.FAILED);
        assertThat(outcome.failure().code()).isEqualTo(FailureCode.MALFORMED_OUTPUT);
    }

    @Test
    void slowToolTimesOutAndIsReportedToModel() {
        var slow = new DiagnosticTool() {
            public String name() { return "slow_tool"; }
            public String description() { return "sleeps"; }
            public String inputSchema() { return "{\"type\":\"object\",\"additionalProperties\":false}"; }
            public List<String> validate(JsonNode a, InvestigationScope s) { return List.of(); }
            public ToolOutput execute(JsonNode a, InvestigationScope s) {
                try { Thread.sleep(5_000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                return new ToolOutput("x", "x", "{}");
            }
        };
        var fastLimits = new AgentProperties(8, 60_000, Duration.ofSeconds(30), Duration.ofMillis(100));
        var outcome = orchestrator(script(new ModelTurn(null, List.of(new ToolCall("s", "slow_tool", "{}")), null, null,
                "tool_use"), finalTurn(report())), List.of(slow), fastLimits).run("inv_t", TestSupport.request(),
                scenarios.find(TestSupport.SCENARIO).orElseThrow());
        assertThat(outcome.trace()).anySatisfy(t -> assertThat(t.detail()).contains("timed out"));
        assertThat(requests.get(1).messages().toString()).contains("TOOL_ERROR");
    }

    // ── helpers ──────────────────────────────────────────────────────────────────────────

    private InvestigationOutcome run(Function<ModelRequest, ModelTurn> behaviour) {
        return orchestrator(behaviour, List.of(tool), limits)
                .run("inv_t", TestSupport.request(), scenarios.find(TestSupport.SCENARIO).orElseThrow());
    }

    private InvestigationOrchestrator orchestrator(Function<ModelRequest, ModelTurn> behaviour,
                                                   List<DiagnosticTool> tools, AgentProperties props) {
        var registry = new ToolRegistry(tools);
        ModelGateway model = new ModelGateway() {
            public ModelTurn next(ModelRequest r) {
                requests.add(r);
                return behaviour.apply(r);
            }
            public String provider() { return "test"; }
            public String modelId() { return "scripted"; }
        };
        return new InvestigationOrchestrator(model, registry, new ToolPolicy(registry, TestSupport.json()),
                new ToolExecutor(), new ReportParser(), new ReportValidator(TestSupport.validator()),
                new PromptLibrary(), props, Clock.systemUTC());
    }

    private static Function<ModelRequest, ModelTurn> script(ModelTurn... turns) {
        AtomicInteger i = new AtomicInteger();
        return r -> turns[Math.min(i.getAndIncrement(), turns.length - 1)];
    }

    private static ModelTurn toolTurn(String args) {
        return new ModelTurn(null, List.of(new ToolCall("call_" + System.nanoTime(), ConsumerMetricsTool.NAME, args)),
                null, null, "tool_use");
    }

    private static ModelTurn finalTurn(String text) {
        return new ModelTurn(text, List.of(), null, null, "end_turn");
    }

    private static String report(String... evidenceIds) {
        String ids = String.join("\",\"", evidenceIds);
        String hyp = evidenceIds.length == 0 ? "" : """
                {"rank":1,"cause":"slow processing","category":"SLOW_PROCESSING","rationale":"see evidence",
                 "evidenceIds":["%s"],"uncertainty":"MEDIUM"}""".formatted(ids);
        return "{\"hypotheses\":[" + hyp + "],\"recommendations\":[],\"missingEvidence\":[]}";
    }

    /** Decorator that counts real executions, to prove rejected calls never run. */
    static final class CountingTool implements DiagnosticTool {
        final AtomicInteger executions = new AtomicInteger();
        private final DiagnosticTool delegate;

        CountingTool(DiagnosticTool delegate) { this.delegate = delegate; }
        public String name() { return delegate.name(); }
        public String description() { return delegate.description(); }
        public String inputSchema() { return delegate.inputSchema(); }
        public List<String> validate(JsonNode a, InvestigationScope s) { return delegate.validate(a, s); }
        public ToolOutput execute(JsonNode a, InvestigationScope s) {
            executions.incrementAndGet();
            return delegate.execute(a, s);
        }
    }
}
