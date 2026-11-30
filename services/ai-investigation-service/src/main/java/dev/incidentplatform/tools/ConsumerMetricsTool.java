package dev.incidentplatform.tools;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import dev.incidentplatform.fixtures.MetricPoint;
import dev.incidentplatform.fixtures.ScenarioRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Read-only: Kafka consumer-group lag and throughput over a time window, from synthetic fixtures.
 * Scope rule: only the investigation's own consumer group, only inside the incident window.
 */
@Component
public class ConsumerMetricsTool implements DiagnosticTool {

    public static final String NAME = "get_consumer_metrics";
    private static final Set<String> ARGS = Set.of("consumerGroup", "windowStart", "windowEnd");

    private final ScenarioRepository scenarios;
    private final JsonMapper json;

    public ConsumerMetricsTool(ScenarioRepository scenarios, JsonMapper json) {
        this.scenarios = scenarios;
        this.json = json;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return "Read-only. Returns Kafka consumer-group lag and ingress/egress throughput (records/s) per "
                + "minute, aggregated across partitions, plus final lag per partition. Use it to see whether "
                + "lag is growing, on which partitions, and whether consumption or production changed.";
    }

    @Override
    public String inputSchema() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "consumerGroup": {"type": "string", "description": "Consumer group ID under investigation"},
                    "windowStart": {"type": "string", "format": "date-time", "description": "ISO-8601 UTC start, inside the incident window"},
                    "windowEnd": {"type": "string", "format": "date-time", "description": "ISO-8601 UTC end, inside the incident window"}
                  },
                  "required": ["consumerGroup", "windowStart", "windowEnd"],
                  "additionalProperties": false
                }""";
    }

    @Override
    public List<String> validate(JsonNode args, InvestigationScope scope) {
        List<String> problems = new ArrayList<>();
        Args.onlyKnownProperties(args, ARGS, problems);
        String group = Args.requiredString(args, "consumerGroup", problems);
        Instant from = Args.requiredInstant(args, "windowStart", problems);
        Instant to = Args.requiredInstant(args, "windowEnd", problems);
        if (group != null && !group.equals(scope.consumerGroup())) {
            problems.add("consumerGroup '" + group + "' is outside this investigation's scope");
        }
        if (from != null && to != null) {
            if (!to.isAfter(from)) {
                problems.add("windowEnd must be after windowStart");
            } else if (!scope.covers(from, to)) {
                problems.add("time range must be inside the incident window " + scope.windowStart() + ".."
                        + scope.windowEnd());
            }
        }
        return problems;
    }

    @Override
    public ToolOutput execute(JsonNode args, InvestigationScope scope) {
        Instant from = Instant.parse(args.get("windowStart").stringValue());
        Instant to = Instant.parse(args.get("windowEnd").stringValue());
        List<MetricPoint> points = scenarios.consumerMetrics(scope.scenarioId()).stream()
                .filter(p -> !p.ts().isBefore(from) && !p.ts().isAfter(to))
                .toList();
        String source = ScenarioRepository.source(scope.scenarioId(), "metrics.json");
        if (points.isEmpty()) {
            return new ToolOutput(source, "No consumer metrics available for this group and window.", "[]");
        }

        // Per-minute totals across partitions.
        Map<Instant, List<MetricPoint>> byMinute = points.stream()
                .collect(Collectors.groupingBy(MetricPoint::ts, TreeMap::new, Collectors.toList()));
        List<Map<String, Object>> series = new ArrayList<>();
        byMinute.forEach((ts, ps) -> series.add(Map.of(
                "ts", ts.toString(),
                "totalLag", ps.stream().mapToLong(MetricPoint::lag).sum(),
                "ingressPerSec", round(ps.stream().mapToDouble(MetricPoint::ingressPerSec).sum()),
                "egressPerSec", round(ps.stream().mapToDouble(MetricPoint::egressPerSec).sum()))));

        Instant last = ((TreeMap<Instant, List<MetricPoint>>) byMinute).lastKey();
        Map<Integer, Long> finalLagByPartition = new TreeMap<>();
        byMinute.get(last).forEach(p -> finalLagByPartition.put(p.partition(), p.lag()));

        long firstLag = (long) series.getFirst().get("totalLag");
        long lastLag = (long) series.getLast().get("totalLag");
        String summary = "Consumer group %s, %s..%s: total lag %d -> %d; ingress %.0f -> %.0f rec/s; egress %.0f -> %.0f rec/s; partitions %s"
                .formatted(scope.consumerGroup(), from, to, firstLag, lastLag,
                        (double) series.getFirst().get("ingressPerSec"), (double) series.getLast().get("ingressPerSec"),
                        (double) series.getFirst().get("egressPerSec"), (double) series.getLast().get("egressPerSec"),
                        finalLagByPartition.keySet());

        String payload = json.writeValueAsString(Map.of(
                "consumerGroup", scope.consumerGroup(),
                "series", series,
                "finalLagByPartition", finalLagByPartition));
        return new ToolOutput(source, summary, payload);
    }

    private static double round(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
