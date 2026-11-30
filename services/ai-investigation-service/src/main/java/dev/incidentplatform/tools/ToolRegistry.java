package dev.incidentplatform.tools;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import dev.incidentplatform.model.ToolSpec;

/**
 * The allowlist. Only tools registered here (Spring beans implementing {@link DiagnosticTool}) exist
 * as far as the model is concerned; any other name is rejected by {@link ToolPolicy}.
 */
@Component
public class ToolRegistry {

    private final Map<String, DiagnosticTool> tools;

    public ToolRegistry(List<DiagnosticTool> tools) {
        this.tools = tools.stream().collect(Collectors.toUnmodifiableMap(DiagnosticTool::name, Function.identity()));
    }

    public Optional<DiagnosticTool> find(String name) {
        return Optional.ofNullable(tools.get(name));
    }

    public List<ToolSpec> specs() {
        return tools.values().stream()
                .sorted((a, b) -> a.name().compareTo(b.name())) // stable order keeps prompts cacheable
                .map(t -> new ToolSpec(t.name(), t.description(), t.inputSchema()))
                .toList();
    }
}
