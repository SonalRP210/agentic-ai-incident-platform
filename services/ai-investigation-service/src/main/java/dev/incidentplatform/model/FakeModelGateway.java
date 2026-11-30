package dev.incidentplatform.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import dev.incidentplatform.model.ConversationMessage.AssistantTurn;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Deterministic stand-in for a real model: replays {@code classpath:fake-scripts/<scenarioId>.json}.
 * Stateless: the turn index is the number of assistant turns already in the conversation, so concurrent
 * investigations don't interfere. Used by default and by every automated test (zero cost, no network).
 */
@Component
@ConditionalOnProperty(name = "incident.model.provider", havingValue = "fake", matchIfMissing = true)
public class FakeModelGateway implements ModelGateway {

    private final JsonMapper json;
    private final AtomicInteger callIds = new AtomicInteger();

    public FakeModelGateway(JsonMapper json) {
        this.json = json;
    }

    @Override
    public ModelTurn next(ModelRequest request) {
        String scenarioId = request.metadata().get("scenarioId");
        JsonNode turns = load(scenarioId).get("turns");
        int index = (int) request.messages().stream().filter(m -> m instanceof AssistantTurn).count();
        if (index >= turns.size()) {
            index = turns.size() - 1; // script ran out: keep answering with its last turn
        }
        JsonNode turn = turns.get(index);

        if (turn.has("toolCalls") && request.allowToolCalls()) {
            List<ToolCall> calls = new ArrayList<>();
            for (JsonNode c : turn.get("toolCalls")) {
                calls.add(new ToolCall("fake_" + callIds.incrementAndGet(), c.get("name").stringValue(),
                        json.writeValueAsString(c.get("arguments"))));
            }
            return new ModelTurn(null, calls, null, null, "tool_use");
        }
        // Final turn (or tool calls not allowed): answer with the script's final report.
        JsonNode last = turns.get(turns.size() - 1);
        JsonNode report = last.has("final") ? last.get("final") : turn.get("final");
        return new ModelTurn(report == null ? "" : json.writeValueAsString(report), List.of(), null, null,
                "end_turn");
    }

    @Override
    public String provider() {
        return "fake";
    }

    @Override
    public String modelId() {
        return "fake-scripted-v1";
    }

    private JsonNode load(String scenarioId) {
        var resource = new ClassPathResource("fake-scripts/" + scenarioId + ".json");
        if (!resource.exists()) {
            throw new ModelUnavailableException("fake model has no script for scenario " + scenarioId);
        }
        try (InputStream in = resource.getInputStream()) {
            return json.readTree(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
