package dev.incidentplatform.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallback;

import dev.incidentplatform.model.ConversationMessage.AssistantTurn;
import dev.incidentplatform.model.ConversationMessage.ToolResult;
import dev.incidentplatform.model.ConversationMessage.ToolResults;
import dev.incidentplatform.model.ConversationMessage.UserText;

/** Contract test of the outgoing request shape (TECH_STACK R3/R4) and response mapping. No network. */
class SpringAiModelGatewayTest {

    private final ChatModel chatModel = mock(ChatModel.class);
    private final SpringAiModelGateway gateway = new SpringAiModelGateway(chatModel,
            new ModelProperties("anthropic", "claude-opus-5-5", 16000, "medium"));

    private final ModelRequest request = new ModelRequest("system prompt",
            List.of(new UserText("investigate"),
                    new AssistantTurn("", List.of(new ToolCall("toolu_1", "get_consumer_metrics", "{\"a\":1}"))),
                    new ToolResults(List.of(new ToolResult("toolu_1", "get_consumer_metrics", "<evidence/>", false)))),
            List.of(new ToolSpec("get_consumer_metrics", "desc",
                    "{\"type\":\"object\",\"properties\":{},\"additionalProperties\":false}")),
            true, Map.of());

    @Test
    void requestNeverSetsSamplingParamsOrForcedToolChoice() {
        AnthropicChatOptions o = (AnthropicChatOptions) gateway.toPrompt(request).getOptions();

        assertThat(o.getTemperature()).isNull();
        assertThat(o.getTopP()).isNull();
        assertThat(o.getTopK()).isNull();
        assertThat(o.getToolChoice().isAuto()).isTrue();
        assertThat(o.getModel()).isEqualTo("claude-opus-5-5");
        assertThat(o.getMaxTokens()).isEqualTo(16000);
        assertThat(o.getToolCallbacks()).singleElement()
                .satisfies(cb -> assertThat(cb.getToolDefinition().inputSchema()).contains("\"additionalProperties\":false"));
    }

    @Test
    void finalSummaryTurnUsesToolChoiceNone() {
        var noTools = new ModelRequest(request.systemPrompt(), request.messages(), request.tools(), false, Map.of());
        assertThat(((AnthropicChatOptions) gateway.toPrompt(noTools).getOptions()).getToolChoice().isNone()).isTrue();
    }

    @Test
    void conversationMapsToSpringAiMessages() {
        Prompt p = gateway.toPrompt(request);
        assertThat(p.getInstructions()).extracting(m -> m.getMessageType())
                .containsExactly(MessageType.SYSTEM, MessageType.USER, MessageType.ASSISTANT, MessageType.TOOL);
        assertThat(((AssistantMessage) p.getInstructions().get(2)).getToolCalls()).singleElement()
                .satisfies(c -> assertThat(c.id()).isEqualTo("toolu_1"));
        assertThat(((ToolResponseMessage) p.getInstructions().get(3)).getResponses()).singleElement()
                .satisfies(r -> assertThat(r.id()).isEqualTo("toolu_1"));
    }

    @Test
    void registeredCallbacksRefuseToExecute() {
        ToolCallback cb = ((AnthropicChatOptions) gateway.toPrompt(request).getOptions()).getToolCallbacks().getFirst();
        assertThatThrownBy(() -> cb.call("{}")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void toolCallsInResponseComeBackUnexecuted() {
        var assistant = AssistantMessage.builder().content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall("toolu_2", "function", "get_consumer_metrics", "{}")))
                .build();
        when(chatModel.call(any(Prompt.class))).thenReturn(new ChatResponse(List.of(new Generation(assistant))));

        ModelTurn turn = gateway.next(request);
        assertThat(turn.isFinal()).isFalse();
        assertThat(turn.toolCalls()).singleElement().satisfies(c -> assertThat(c.name()).isEqualTo("get_consumer_metrics"));
    }

    @Test
    void providerErrorsBecomeModelUnavailable() {
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("529 overloaded"));
        assertThatThrownBy(() -> gateway.next(request)).isInstanceOf(ModelUnavailableException.class)
                .hasMessageContaining("overloaded");
    }
}
