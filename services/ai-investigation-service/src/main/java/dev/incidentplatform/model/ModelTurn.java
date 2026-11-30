package dev.incidentplatform.model;

import java.util.List;

/** One model response. No tool calls = the model considers itself done and {@code text} holds the report. */
public record ModelTurn(String text, List<ToolCall> toolCalls, Long inputTokens, Long outputTokens,
                        String stopReason) {

    public boolean isFinal() {
        return toolCalls == null || toolCalls.isEmpty();
    }
}
