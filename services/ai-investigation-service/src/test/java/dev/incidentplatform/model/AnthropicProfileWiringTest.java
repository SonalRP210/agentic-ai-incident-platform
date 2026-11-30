package dev.incidentplatform.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** The "anthropic" profile wires the real adapter. A dummy key is enough: no request is ever sent here. */
@SpringBootTest(properties = "spring.ai.anthropic.api-key=dummy-not-used")
@ActiveProfiles("anthropic")
class AnthropicProfileWiringTest {

    @Autowired
    ModelGateway gateway;
    @Autowired
    ChatModel chatModel;

    @Test
    void anthropicProfileSelectsSpringAiAdapter() {
        assertThat(gateway).isInstanceOf(SpringAiModelGateway.class);
        assertThat(gateway.modelId()).isEqualTo("claude-opus-5-5");
        assertThat(chatModel).isInstanceOf(AnthropicChatModel.class);
    }
}
