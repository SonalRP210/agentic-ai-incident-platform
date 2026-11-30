package dev.incidentplatform.model;

/** What the model is told about a tool: name, description, JSON Schema for its input. */
public record ToolSpec(String name, String description, String inputSchemaJson) {
}
