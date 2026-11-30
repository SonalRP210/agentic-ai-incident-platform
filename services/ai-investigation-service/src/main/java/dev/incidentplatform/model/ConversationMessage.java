package dev.incidentplatform.model;

import java.util.List;

/** Provider-neutral conversation history. Adapters translate this to their SDK's message types. */
public sealed interface ConversationMessage {

    record UserText(String text) implements ConversationMessage {
    }

    record AssistantTurn(String text, List<ToolCall> toolCalls) implements ConversationMessage {
    }

    /** All results for one assistant turn travel together, in one message. */
    record ToolResults(List<ToolResult> results) implements ConversationMessage {
    }

    record ToolResult(String toolCallId, String toolName, String content, boolean isError) {
    }
}
