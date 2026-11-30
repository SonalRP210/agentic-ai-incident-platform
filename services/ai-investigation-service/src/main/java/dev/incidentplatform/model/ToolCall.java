package dev.incidentplatform.model;

/** A tool invocation *requested* by the model. Untrusted: arguments are raw JSON from the model. */
public record ToolCall(String id, String name, String argumentsJson) {
}
