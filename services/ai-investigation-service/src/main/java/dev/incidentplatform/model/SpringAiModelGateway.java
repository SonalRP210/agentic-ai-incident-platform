package dev.incidentplatform.model;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.ToolChoice;
import com.anthropic.models.messages.ToolChoiceAuto;
import com.anthropic.models.messages.ToolChoiceNone;

import dev.incidentplatform.model.ConversationMessage.AssistantTurn;
import dev.incidentplatform.model.ConversationMessage.ToolResults;
import dev.incidentplatform.model.ConversationMessage.UserText;

/**
 * Adapter from our {@link ModelGateway} port to Spring AI's {@link ChatModel} (Anthropic in M1).
 *
 * <p>Spike result (docs/TECH_STACK.md R2): in Spring AI 2.1.0, {@code AnthropicChatModel.call()} only
 * <em>resolves</em> tool definitions; executing tool calls happens in the ChatClient advisor layer, which we
 * do not use. So calling {@code ChatModel} directly hands tool-call requests back to us. As a second line of
 * defence the callbacks we register are definition-only and throw if anything tries to execute them.
 *
 * <p>R3/R4: never set temperature/topP/topK; tool_choice is only ever {@code auto} or {@code none}.
 * Spring AI types stay inside this class.
 */
@Component
@ConditionalOnProperty(name = "incident.model.provider", havingValue = "anthropic")
public class SpringAiModelGateway implements ModelGateway {

    private final ChatModel chatModel;
    private final ModelProperties props;

    public SpringAiModelGateway(ChatModel chatModel, ModelProperties props) {
        this.chatModel = chatModel;
        this.props = props;
    }

    @Override
    public ModelTurn next(ModelRequest request) {
        Prompt prompt = toPrompt(request);
        ChatResponse response;
        try {
            response = chatModel.call(prompt);
        } catch (RuntimeException e) {
            // The Anthropic SDK has already retried 408/409/429/5xx (max-retries); this is final.
            throw new ModelUnavailableException(e.getClass().getSimpleName() + ": " + truncate(e.getMessage()), e);
        }
        return fromResponse(response);
    }

    @Override
    public String provider() {
        return "anthropic";
    }

    @Override
    public String modelId() {
        return props.modelId();
    }

    Prompt toPrompt(ModelRequest request) {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(request.systemPrompt()));
        for (ConversationMessage m : request.messages()) {
            switch (m) {
                case UserText u -> messages.add(new UserMessage(u.text()));
                case AssistantTurn a -> messages.add(AssistantMessage.builder()
                        .content(a.text() == null ? "" : a.text())
                        .toolCalls(a.toolCalls().stream()
                                .map(c -> new AssistantMessage.ToolCall(c.id(), "function", c.name(), c.argumentsJson()))
                                .toList())
                        .build());
                case ToolResults r -> messages.add(ToolResponseMessage.builder()
                        .responses(r.results().stream()
                                .map(t -> new ToolResponseMessage.ToolResponse(t.toolCallId(), t.toolName(), t.content()))
                                .toList())
                        .build());
            }
        }

        List<ToolCallback> tools = request.tools().stream().map(DefinitionOnlyToolCallback::new)
                .map(ToolCallback.class::cast).toList();
        ToolChoice choice = request.allowToolCalls()
                ? ToolChoice.ofAuto(ToolChoiceAuto.builder().build())
                : ToolChoice.ofNone(ToolChoiceNone.builder().build());

        AnthropicChatOptions options = AnthropicChatOptions.builder()
                .model(props.modelId())
                .maxTokens(props.maxTokens())
                .effort(OutputConfig.Effort.of(props.effort()))
                .toolCallbacks(tools)
                .toolChoice(choice)
                .build();
        return Prompt.builder().messages(messages).chatOptions(options).build();
    }

    ModelTurn fromResponse(ChatResponse response) {
        Generation g = response.getResult();
        if (g == null) {
            throw new ModelUnavailableException("empty response from model");
        }
        AssistantMessage out = g.getOutput();
        List<ToolCall> calls = out.getToolCalls().stream()
                .map(c -> new ToolCall(c.id(), c.name(), c.arguments()))
                .toList();
        Usage usage = response.getMetadata() == null ? null : response.getMetadata().getUsage();
        Long in = usage == null || usage.getPromptTokens() == null ? null : usage.getPromptTokens().longValue();
        Long outTokens = usage == null || usage.getCompletionTokens() == null ? null
                : usage.getCompletionTokens().longValue();
        String stop = g.getMetadata() == null ? null : g.getMetadata().getFinishReason();
        if (stop != null && stop.equalsIgnoreCase("refusal")) {
            throw new ModelUnavailableException("model declined the request (refusal)");
        }
        return new ModelTurn(out.getText(), calls, in, outTokens, stop);
    }

    private static String truncate(String s) {
        return s == null ? "" : s.length() > 300 ? s.substring(0, 300) + "…" : s;
    }

    /** Exposes a tool's schema to the model; refuses to run. Execution belongs to the orchestrator. */
    static final class DefinitionOnlyToolCallback implements ToolCallback {
        private final ToolDefinition definition;

        DefinitionOnlyToolCallback(ToolSpec spec) {
            this.definition = ToolDefinition.builder()
                    .name(spec.name())
                    .description(spec.description())
                    .inputSchema(spec.inputSchemaJson())
                    .build();
        }

        @Override
        public ToolDefinition getToolDefinition() {
            return definition;
        }

        @Override
        public String call(String toolInput) {
            throw new IllegalStateException("Tool execution is owned by InvestigationOrchestrator (ADR-0003)");
        }
    }
}
