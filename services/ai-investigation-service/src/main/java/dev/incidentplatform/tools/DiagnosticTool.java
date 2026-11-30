package dev.incidentplatform.tools;

import java.util.List;

import tools.jackson.databind.JsonNode;

/**
 * A read-only diagnostic capability. Implementations must not change any state outside the process.
 * {@link #validate} runs before {@link #execute}, called by {@link ToolPolicy}, never by the model.
 */
public interface DiagnosticTool {

    String name();

    String description();

    /** JSON Schema with {@code additionalProperties:false}; sent to the model as the tool definition. */
    String inputSchema();

    /** Argument and scope checks. Empty list = allowed. */
    List<String> validate(JsonNode arguments, InvestigationScope scope);

    ToolOutput execute(JsonNode arguments, InvestigationScope scope);
}
