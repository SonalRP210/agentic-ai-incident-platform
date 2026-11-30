package dev.incidentplatform.tools;

/** @param summary short human/model-readable digest; @param payload the data itself (JSON text) */
public record ToolOutput(String source, String summary, String payload) {
}
