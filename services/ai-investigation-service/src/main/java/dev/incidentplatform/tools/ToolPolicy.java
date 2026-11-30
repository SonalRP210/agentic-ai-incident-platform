package dev.incidentplatform.tools;

import java.util.List;

import org.springframework.stereotype.Component;

import dev.incidentplatform.model.ToolCall;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Authorization for model-requested tool calls, decided in code (SECURITY.md rule 2):
 * allowlisted name -> arguments are a JSON object -> tool-specific schema and scope checks.
 */
@Component
public class ToolPolicy {

    private final ToolRegistry registry;
    private final JsonMapper json;

    public ToolPolicy(ToolRegistry registry, JsonMapper json) {
        this.registry = registry;
        this.json = json;
    }

    public PolicyDecision authorize(ToolCall call, InvestigationScope scope) {
        var tool = registry.find(call.name());
        if (tool.isEmpty()) {
            return PolicyDecision.reject("tool '" + call.name() + "' is not allowlisted");
        }
        JsonNode args;
        try {
            args = json.readTree(call.argumentsJson() == null ? "{}" : call.argumentsJson());
        } catch (JacksonException e) {
            return PolicyDecision.reject("arguments are not valid JSON");
        }
        if (!args.isObject()) {
            return PolicyDecision.reject("arguments must be a JSON object");
        }
        List<String> problems = tool.get().validate(args, scope);
        if (!problems.isEmpty()) {
            return PolicyDecision.reject(String.join("; ", problems));
        }
        return PolicyDecision.allow(tool.get(), args);
    }
}
