package dev.incidentplatform.fixtures;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Repository;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Loads synthetic fixtures from {@code classpath:scenarios/<id>/}. Read-only, loaded once at startup. */
@Repository
public class ScenarioRepository {

    private static final String ROOT = "classpath:scenarios/";

    private final JsonMapper json;
    private final PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
    private final Map<String, Scenario> scenarios;

    public ScenarioRepository(JsonMapper json) {
        this.json = json;
        try {
            this.scenarios = Stream.of(resolver.getResources(ROOT + "*/scenario.json"))
                    .map(r -> read(r, Scenario.class))
                    .collect(Collectors.toUnmodifiableMap(Scenario::scenarioId, Function.identity()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Optional<Scenario> find(String scenarioId) {
        return Optional.ofNullable(scenarios.get(scenarioId));
    }

    public List<MetricPoint> consumerMetrics(String scenarioId) {
        Resource r = resolver.getResource(ROOT + scenarioId + "/metrics.json");
        if (!r.exists()) {
            return List.of();
        }
        try (InputStream in = r.getInputStream()) {
            return json.readValue(in, new TypeReference<List<MetricPoint>>() { });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Source label recorded on evidence so reviewers can trace it back to a fixture file. */
    public static String source(String scenarioId, String file) {
        return "fixture:" + scenarioId + "/" + file;
    }

    private <T> T read(Resource r, Class<T> type) {
        try (InputStream in = r.getInputStream()) {
            return json.readValue(in, type);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
