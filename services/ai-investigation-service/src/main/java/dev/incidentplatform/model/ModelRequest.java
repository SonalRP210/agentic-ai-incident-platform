package dev.incidentplatform.model;

import java.util.List;
import java.util.Map;

/**
 * @param allowToolCalls false on the final "summarize now" turn: tools stay declared (the API needs them
 *                       when history contains tool calls) but the adapter sets tool_choice=none
 * @param metadata       non-prompt context such as scenarioId; used by the fake, ignored by real providers
 */
public record ModelRequest(String systemPrompt, List<ConversationMessage> messages, List<ToolSpec> tools,
                           boolean allowToolCalls, Map<String, String> metadata) {
}
