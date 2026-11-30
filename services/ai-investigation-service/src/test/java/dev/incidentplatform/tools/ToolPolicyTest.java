package dev.incidentplatform.tools;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.incidentplatform.TestSupport;
import dev.incidentplatform.fixtures.ScenarioRepository;
import dev.incidentplatform.model.ToolCall;

class ToolPolicyTest {

    private final ScenarioRepository scenarios = new ScenarioRepository(TestSupport.json());
    private final ConsumerMetricsTool tool = new ConsumerMetricsTool(scenarios, TestSupport.json());
    private final ToolPolicy policy = new ToolPolicy(new ToolRegistry(List.of(tool)), TestSupport.json());
    private final InvestigationScope scope = InvestigationScope.of(TestSupport.request(),
            scenarios.find(TestSupport.SCENARIO).orElseThrow());

    @Test
    void allowsInScopeCall() {
        var d = policy.authorize(call("get_consumer_metrics", args("event-consumer-cg", "10:00", "10:30")), scope);
        assertThat(d.allowed()).isTrue();
    }

    @Test
    void rejectsToolThatIsNotAllowlisted() {
        var d = policy.authorize(call("restart_pod", "{}"), scope);
        assertThat(d.allowed()).isFalse();
        assertThat(d.reason()).contains("not allowlisted");
    }

    /** Acceptance test 6 (unit level): out-of-scope consumer group. */
    @Test
    void rejectsOutOfScopeConsumerGroup() {
        var d = policy.authorize(call("get_consumer_metrics", args("payments-cg", "10:00", "10:30")), scope);
        assertThat(d.allowed()).isFalse();
        assertThat(d.reason()).contains("outside this investigation's scope");
    }

    @Test
    void rejectsTimeRangeOutsideIncidentWindow() {
        var d = policy.authorize(call("get_consumer_metrics", args("event-consumer-cg", "09:00", "10:30")), scope);
        assertThat(d.allowed()).isFalse();
        assertThat(d.reason()).contains("inside the incident window");
    }

    @Test
    void rejectsUnexpectedArgumentsAndBadJson() {
        assertThat(policy.authorize(call("get_consumer_metrics",
                "{\"consumerGroup\":\"event-consumer-cg\",\"windowStart\":\"2026-12-01T10:00:00Z\","
                        + "\"windowEnd\":\"2026-12-01T10:30:00Z\",\"sql\":\"DROP TABLE x\"}"), scope).reason())
                .contains("unexpected argument 'sql'");
        assertThat(policy.authorize(call("get_consumer_metrics", "{not json"), scope).allowed()).isFalse();
        assertThat(policy.authorize(call("get_consumer_metrics", "[]"), scope).allowed()).isFalse();
    }

    @Test
    void executionSummarisesFixture() {
        var d = policy.authorize(call("get_consumer_metrics", args("event-consumer-cg", "10:00", "10:30")), scope);
        var out = tool.execute(d.arguments(), scope);
        assertThat(out.source()).isEqualTo("fixture:lag-slow-consumer-01/metrics.json");
        assertThat(out.summary()).contains("total lag 585 -> 263025");
    }

    private static ToolCall call(String name, String args) {
        return new ToolCall("c1", name, args);
    }

    private static String args(String group, String from, String to) {
        return "{\"consumerGroup\":\"%s\",\"windowStart\":\"2026-12-01T%s:00Z\",\"windowEnd\":\"2026-12-01T%s:00Z\"}"
                .formatted(group, from, to);
    }
}
